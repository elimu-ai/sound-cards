package ai.elimu.soundcards.task

import ai.elimu.analytics.utils.AssessmentEventUtil
import ai.elimu.content_provider.utils.ContentProviderUtil
import ai.elimu.content_provider.utils.converter.CursorToLetterSoundGsonConverter
import ai.elimu.model.v2.enums.content.LiteracySkill
import ai.elimu.model.v2.enums.content.sound.Viseme
import ai.elimu.model.v2.gson.content.ImageGson
import ai.elimu.model.v2.gson.content.LetterSoundGson
import ai.elimu.model.v2.gson.content.WordGson
import ai.elimu.soundcards.BuildConfig
import ai.elimu.soundcards.R
import ai.elimu.soundcards.util.MediaPlayerHelper
import ai.elimu.soundcards.util.TtsHelper
import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Initial sound identification: the student hears a sound and has to pick, out of two picture cards,
 * the one whose word starts with that sound.
 */
class OnsetSoundViewModel(private val app: Application) : AndroidViewModel(app) {

    private val TAG = "OnsetSoundViewModel"

    private val _uiState = MutableStateFlow(OnsetSoundUiState())
    val uiState: StateFlow<OnsetSoundUiState> = _uiState.asStateFlow()

    private val _events = Channel<OnsetSoundEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /**
     * The (max 10) most frequent words that start with an unlocked letter-sound correspondence
     * and have a corresponding image. Populated by [loadWords].
     */
    private var wordsWithImage: List<WordGson> = emptyList()

    /**
     * The first letter-sound of each word in [wordsWithImage], i.e. the letter-sound
     * representing the onset sound of the word. The key is the word ID.
     */
    private val onsetLetterSoundByWordId: MutableMap<Long, LetterSoundGson> = mutableMapOf()

    private var areWordsLoaded = false

    /**
     * The number of tasks that the student has completed. The word of the next task is the one at
     * this position in [wordsWithImage].
     */
    private var correctlySelectedCount = 0

    /**
     * IDs of the target words whose assessment event has been reported. Only the student's first
     * answer in each task is reported.
     */
    private val reportedWordIds: MutableSet<Long> = mutableSetOf()

    /**
     * When the current task was opened, in [SystemClock.elapsedRealtime] milliseconds.
     */
    private var taskStartedAtMs = 0L

    private var taskCounter = 0

    private var currentTask: Task? = null

    /**
     * Runs the sequence of events of a task (sounds, animations, enabling of clicks). It is
     * cancelled when the screen stops, and restarted when it starts again.
     */
    private var taskJob: Job? = null

    /**
     * Runs while the onset sound is being played (and the mouth animated).
     */
    private var mouthJob: Job? = null

    /**
     * What the student is currently asked.
     */
    private class Task(
        val targetWord: WordGson,
        val distractorWord: WordGson,
        val correctSide: CardSide,
        val leftWord: WordGson,
        val rightWord: WordGson,

        /**
         * The onset sound, e.g. "k" for the word "cat".
         */
        val onsetIpa: String,

        /**
         * The mouth shapes of the onset sound, in the order they are made.
         */
        val onsetVisemes: List<Viseme>
    )

    /**
     * Starts (or restarts) the current task. Called when the screen starts.
     */
    fun onStart() {
        Log.i(TAG, "onStart")

        taskJob?.cancel()
        taskJob = viewModelScope.launch {
            if (!areWordsLoaded) {
                loadWords()
            }

            // Each task needs two different words to choose between
            if (wordsWithImage.size < 2) {
                Log.w(TAG, "Not enough words with images to create a task")
                _events.send(OnsetSoundEvent.NotEnoughWords)
                return@launch
            }

            runNextTask()
        }
    }

    /**
     * Cancels the pending events of the current task. It will be restarted in [onStart].
     */
    fun onStop() {
        Log.i(TAG, "onStop")

        taskJob?.cancel()
        mouthJob?.cancel()
    }

    /**
     * Lets the student hear the sound (and see the mouth) again.
     */
    fun onMouthClicked() {
        Log.i(TAG, "onMouthClicked")

        val task = currentTask ?: return
        if (_uiState.value.task?.phase != TaskPhase.AWAITING_ANSWER) {
            return
        }
        playSoundAndAnimateMouth(task)
    }

    fun onCardClicked(side: CardSide) {
        Log.i(TAG, "onCardClicked: $side")

        val task = currentTask ?: return
        if (_uiState.value.task?.phase != TaskPhase.AWAITING_ANSWER) {
            return
        }

        val wordsPresented = listOf(task.leftWord, task.rightWord)
        if (side == task.correctSide) {
            Log.i(TAG, "Correct card")
            reportAssessmentEvent(
                targetWord = task.targetWord,
                selectedWord = task.targetWord,
                wordsPresented = wordsPresented
            )
            onCorrectCardSelected(side)
        } else {
            Log.i(TAG, "Incorrect card")
            reportAssessmentEvent(
                targetWord = task.targetWord,
                selectedWord = task.distractorWord,
                wordsPresented = wordsPresented
            )
            MediaPlayerHelper.play(app, R.raw.alternative_incorrect)
            updateCard(side) { it.copy(shakeCount = it.shakeCount + 1) }
        }
    }

    /**
     * Fetches words starting with one of the unlocked letter-sound correspondences.
     */
    private suspend fun loadWords() = withContext(Dispatchers.IO) {
        // TODO: Only include the letter-sounds that the student has unlocked (see https://github.com/elimu-ai/herufi/issues/6).
        //  Until the unlocking mechanism exists, all available letter-sounds are treated as unlocked.
        val unlockedLetterSoundIds = ContentProviderUtil.getAllLetterSoundGsons(
            app,
            BuildConfig.CONTENT_PROVIDER_APPLICATION_ID
        ).mapNotNull { it.id }.toSet()
        Log.i(TAG, "unlockedLetterSoundIds.size: ${unlockedLetterSoundIds.size}")

        val allWordsByUsageCount = ContentProviderUtil.getAllWordGsons(
            app,
            BuildConfig.CONTENT_PROVIDER_APPLICATION_ID
        ).sortedByDescending { word ->
            word.usageCount ?: 0
        }
        Log.i(TAG, "allWordsByUsageCount.size: ${allWordsByUsageCount.size}")

        // Pick the most frequent words that start with an unlocked letter-sound and have been
        // used as an image label. Stop as soon as enough words have been found.
        val words = mutableListOf<WordGson>()
        for (word in allWordsByUsageCount) {
            val wordId = word.id ?: continue

            // The onset sound of a word is the first letter-sound of its letter-sound sequence
            val onsetLetterSound = getOnsetLetterSound(wordId) ?: continue
            if (onsetLetterSound.id !in unlockedLetterSoundIds) {
                continue
            }

            val imageGsons = ContentProviderUtil.getImageGsons(
                wordId,
                app,
                BuildConfig.CONTENT_PROVIDER_APPLICATION_ID
            )
            if (imageGsons.isEmpty()) {
                continue
            }

            Log.i(TAG, "Adding \"${word.text}\"...")
            words.add(word)
            onsetLetterSoundByWordId[wordId] = onsetLetterSound
            if (words.size == MAX_WORDS) {
                break
            }
        }
        Log.i(TAG, "wordsWithImage.size: ${words.size}")

        wordsWithImage = words
        areWordsLoaded = true
    }

    private suspend fun runNextTask() {
        Log.i(TAG, "runNextTask")

        if (correctlySelectedCount == wordsWithImage.size) {
            // TODO: show congratulations page
            _events.send(OnsetSoundEvent.Finished)
            return
        }

        val progress = correctlySelectedCount.toFloat() / wordsWithImage.size
        _uiState.update { it.copy(progress = progress) }

        // The word whose onset sound will be played
        val targetWord = wordsWithImage[correctlySelectedCount]
        Log.i(TAG, "targetWord.text: ${targetWord.text}")
        val targetOnsetLetterSound = onsetLetterSoundByWordId[targetWord.id]

        // The distractor, preferably a word with a different onset sound
        val otherWords = wordsWithImage.filter { it != targetWord }
        val wordsWithDifferentOnsetSound = otherWords.filter {
            onsetLetterSoundByWordId[it.id]?.id != targetOnsetLetterSound?.id
        }
        val distractorWord = (wordsWithDifferentOnsetSound.ifEmpty { otherWords }).random()
        Log.i(TAG, "distractorWord.text: ${distractorWord.text}")

        taskStartedAtMs = SystemClock.elapsedRealtime()

        val (targetCard, distractorCard) = withContext(Dispatchers.IO) {
            createCard(targetWord) to createCard(distractorWord)
        }

        // Randomize which of the two cards is the correct one
        val isLeftCorrect = Math.random() > .5
        val leftCard = if (isLeftCorrect) targetCard else distractorCard
        val rightCard = if (isLeftCorrect) distractorCard else targetCard

        // The onset sound, e.g. "k" for the word "cat"
        val onsetIpa = targetOnsetLetterSound?.sounds
            ?.joinToString(separator = "") { it.valueIpa.orEmpty() }
            .orEmpty()
        Log.i(TAG, "onsetIpa: /$onsetIpa/")

        // The mouth shapes of the onset sound, in the order they are made
        val onsetVisemes = targetOnsetLetterSound?.sounds
            ?.flatMap { it.visemes.orEmpty() }
            .orEmpty()
        Log.i(TAG, "onsetVisemes: $onsetVisemes")

        val task = Task(
            targetWord = targetWord,
            distractorWord = distractorWord,
            correctSide = if (isLeftCorrect) CardSide.LEFT else CardSide.RIGHT,
            leftWord = leftCard.word,
            rightWord = rightCard.word,
            onsetIpa = onsetIpa,
            onsetVisemes = onsetVisemes
        )

        // Prevent clicks until the sound and both words have been presented
        mouthJob?.cancel()
        currentTask = task
        _uiState.update {
            it.copy(
                task = TaskUiState(
                    id = ++taskCounter,
                    leftCard = leftCard.toUiState(),
                    rightCard = rightCard.toUiState(),
                    phase = TaskPhase.PRESENTING
                )
            )
        }
        MediaPlayerHelper.play(app, R.raw.shuffle_cards)

        // 1. "Which word begins with this sound?"
        delay(1000)
        TtsHelper.speak(app, app.getString(R.string.which_word_begins_with_this_sound))

        // 2. Play the sound, and animate the mouth of the emoji
        delay(PAUSE_BEFORE_PLAYING_SOUND_MS)
        playSoundAndAnimateMouth(task)

        // 3. Play the first word
        // Always play the left card first, and then the right card, so that the order does not reveal the answer
        delay(2000)
        playWord(task.leftWord)
        updateCard(CardSide.LEFT) { it.copy(pulseCount = it.pulseCount + 1) }

        // 4. Play the second word, and enable selection
        delay(2000)
        playWord(task.rightWord)
        updateCard(CardSide.RIGHT) { it.copy(pulseCount = it.pulseCount + 1) }
        updateTask { it.copy(phase = TaskPhase.AWAITING_ANSWER) }
    }

    private fun onCorrectCardSelected(correctSide: CardSide) {
        Log.i(TAG, "onCorrectCardSelected")

        MediaPlayerHelper.play(app, R.raw.alternative_correct)

        correctlySelectedCount++

        // Prevent further clicks
        updateCard(correctSide) { it.copy(isCorrectlySelected = true) }
        updateTask { it.copy(phase = TaskPhase.ANSWERED) }

        taskJob = viewModelScope.launch {
            delay(2000)

            updateTask { it.copy(phase = TaskPhase.EXITING) }
            MediaPlayerHelper.play(app, R.raw.swipe_cards)

            // Wait for the cards to disappear before loading the next task
            delay(EXIT_ANIMATION_DURATION_MS)
            runNextTask()
        }
    }

    /**
     * Reports the student's answer to the Analytics application
     * (https://github.com/elimu-ai/analytics). Answers after the first one are ignored, so that
     * a correct second attempt is not counted as mastery.
     *
     * @param targetWord The word starting with the sound that was played.
     * @param selectedWord The word of the card that the student pressed.
     * @param wordsPresented The words of the two cards, in the order they are displayed.
     */
    private fun reportAssessmentEvent(
        targetWord: WordGson,
        selectedWord: WordGson,
        wordsPresented: List<WordGson>
    ) {
        Log.i(TAG, "reportAssessmentEvent")

        // The sound being assessed is the first sound of the target word
        val onsetSound = onsetLetterSoundByWordId[targetWord.id]?.sounds?.firstOrNull() ?: return
        if (!reportedWordIds.add(targetWord.id)) {
            return
        }

        val additionalData = JSONObject()
            .put("sound_id", onsetSound.id)
            .put("word_ids_presented", JSONArray(wordsPresented.map { it.id }))
            .put("word_id_selected", JSONArray(listOf(selectedWord.id)))

        AssessmentEventUtil.reportLiteracyAssessmentEvent(
            literacySkill = LiteracySkill.PHONEMIC_AWARENESS,
            masteryScore = if (selectedWord.id == targetWord.id) 1.0f else 0.0f,
            timeSpentMs = SystemClock.elapsedRealtime() - taskStartedAtMs,
            additionalData = additionalData,
            context = app,
            analyticsApplicationId = BuildConfig.ANALYTICS_APPLICATION_ID
        )
    }

    /**
     * Plays the sound and, at the same time, animates the mouth of the emoji. Ignored while a
     * previous playback is still in progress, so that repeated presses don't overlap.
     */
    private fun playSoundAndAnimateMouth(task: Task) {
        if (mouthJob?.isActive == true) {
            Log.i(TAG, "Sound is already playing")
            return
        }

        mouthJob = viewModelScope.launch {
            Log.i(TAG, "playSound")
            TtsHelper.speakSound(app, task.onsetIpa)

            // Show one viseme after the other. Nothing is animated if the sound has no visemes.
            for (viseme in task.onsetVisemes) {
                Log.i(TAG, "Animating viseme: $viseme")
                _uiState.update {
                    it.copy(mouth = MouthUiState(viseme, it.mouth.animationCount + 1))
                }
                delay(MOUTH_ANIMATION_DURATION_MS)
            }
            if (task.onsetVisemes.isEmpty()) {
                delay(MOUTH_ANIMATION_DURATION_MS)
            }
        }
    }

    private fun playWord(word: WordGson) {
        Log.i(TAG, "playWord")

        // Look up corresponding Audio recording
        Log.d(TAG, "Looking up \"" + word.text + "\"")
        // TODO: Play the audio recording of the word once the Content Provider exposes it.
        //  Until then, fall back to TTS.
        TtsHelper.speak(app, word.text)
    }

    private fun updateTask(transform: (TaskUiState) -> TaskUiState) {
        _uiState.update { state ->
            state.copy(task = state.task?.let(transform))
        }
    }

    private fun updateCard(side: CardSide, transform: (CardUiState) -> CardUiState) {
        updateTask { task ->
            when (side) {
                CardSide.LEFT -> task.copy(leftCard = transform(task.leftCard))
                CardSide.RIGHT -> task.copy(rightCard = transform(task.rightCard))
            }
        }
    }

    /**
     * A picture card, showing one of the images that is labeled by [word].
     */
    private class Card(
        val word: WordGson,
        val bitmap: Bitmap?,
        val backgroundColor: Int
    ) {
        fun toUiState() = CardUiState(
            image = bitmap?.asImageBitmap(),
            backgroundColor = Color(backgroundColor)
        )
    }

    private fun createCard(word: WordGson): Card {
        val imageGsons = ContentProviderUtil.getImageGsons(
            word.id,
            app,
            BuildConfig.CONTENT_PROVIDER_APPLICATION_ID
        )
        val bitmap = imageGsons.randomOrNull()?.let { loadBitmap(it) }
        return Card(word, bitmap, getDominantColor(bitmap, 20))
    }

    /**
     * Loads the image file through the Content Provider application.
     */
    private fun loadBitmap(imageGson: ImageGson): Bitmap? {
        val imageUri =
            "content://${BuildConfig.CONTENT_PROVIDER_APPLICATION_ID}.provider.image_provider/images/${imageGson.id}".toUri()
        Log.i(TAG, "imageUri: $imageUri")
        return try {
            app.contentResolver.openInputStream(imageUri)
                ?.use { BitmapFactory.decodeStream(it) }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load image ${imageGson.id}", e)
            null
        }
    }

    /**
     * Returns the average color of the (non-transparent) pixels of the [bitmap], with the given
     * [alpha] applied.
     */
    private fun getDominantColor(bitmap: Bitmap?, alpha: Int): Int {
        if (bitmap == null) {
            return AndroidColor.argb(alpha, 103, 58, 183)
        }

        val sampleSize = 16
        val sample = Bitmap.createScaledBitmap(bitmap, sampleSize, sampleSize, true)
        var red = 0L
        var green = 0L
        var blue = 0L
        var count = 0L
        for (x in 0 until sampleSize) {
            for (y in 0 until sampleSize) {
                val pixel = sample.getPixel(x, y)
                if (AndroidColor.alpha(pixel) < 128) {
                    continue
                }
                red += AndroidColor.red(pixel)
                green += AndroidColor.green(pixel)
                blue += AndroidColor.blue(pixel)
                count++
            }
        }
        if (count == 0L) {
            return AndroidColor.argb(alpha, 103, 58, 183)
        }
        return AndroidColor.argb(alpha, (red / count).toInt(), (green / count).toInt(), (blue / count).toInt())
    }

    /**
     * Returns the first letter-sound of the given word, or `null` if it has none.
     */
    private fun getOnsetLetterSound(wordId: Long): LetterSoundGson? {
        val letterSoundsUri =
            "content://${BuildConfig.CONTENT_PROVIDER_APPLICATION_ID}.provider.letter_sound_provider/letter_sounds/by-word-id/$wordId".toUri()
        val cursor = app.contentResolver.query(letterSoundsUri, null, null, null, null) ?: return null
        cursor.use {
            // The letter-sounds are ordered by their position in the word
            if (it.moveToFirst()) {
                return CursorToLetterSoundGsonConverter.getLetterSoundGson(
                    it,
                    app,
                    BuildConfig.CONTENT_PROVIDER_APPLICATION_ID
                )
            }
        }
        return null
    }

    companion object {
        /**
         * The number of tasks (words) in one session.
         */
        private const val MAX_WORDS = 10

        private const val PAUSE_BEFORE_PLAYING_SOUND_MS = 2500L

        /**
         * How long it takes the mouth to move from neutral to the shape of a viseme, and back
         * (2 x 500 ms, see the `u1f603_mouth_*` animators).
         */
        private const val MOUTH_ANIMATION_DURATION_MS = 1000L

        /**
         * How long it takes the cards to disappear. See `OnsetSoundScreen`.
         */
        const val EXIT_ANIMATION_DURATION_MS = 500L
    }
}
