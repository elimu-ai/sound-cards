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
import ai.elimu.soundcards.util.mouthDrawableResId
import ai.elimu.soundcards.util.parseDominantColor
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.AnimatedVectorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.animation.AnimationUtils
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.net.toUri
import org.json.JSONArray
import org.json.JSONObject

/**
 * Initial sound identification: the student hears a sound and has to pick, out of two picture cards,
 * the one whose word starts with that sound.
 */
class OnsetSoundActivity : AppCompatActivity() {

    private val TAG = "OnsetSoundActivity"

    /**
     * One word for each of the (max 10) most frequent onset sounds, ordered by the usage count of
     * the sound. Each word is the most frequent one that starts with the sound, starts with an
     * unlocked letter-sound correspondence, and has a corresponding image. Populated in [onCreate].
     */
    private var wordsWithImage: MutableList<WordGson> = mutableListOf()

    /**
     * The first letter-sound of each word in [wordsWithImage], i.e. the letter-sound
     * representing the onset sound of the word. The key is the word ID.
     */
    private val onsetLetterSoundByWordId: MutableMap<Long, LetterSoundGson> = mutableMapOf()

    private var wordsCorrectlySelected: MutableList<WordGson?>? = null

    /**
     * IDs of the target words whose assessment event has been reported. Only the student's first
     * answer in each task is reported.
     */
    private val reportedWordIds: MutableSet<Long> = mutableSetOf()

    /**
     * When the current task was opened, in [SystemClock.elapsedRealtime] milliseconds.
     */
    private var taskStartedAtMs = 0L

    private var emojiImageView: ImageView? = null

    private var progressBar: ProgressBar? = null

    private var alt1CardView: CardView? = null
    private var alt1ImageView: ImageView? = null

    private var alt2CardView: CardView? = null
    private var alt2ImageView: ImageView? = null

    /**
     * Used for scheduling the sequence of events of a task (sounds, animations, enabling of clicks).
     * All pending callbacks are removed when the activity stops.
     */
    private val handler = Handler(Looper.getMainLooper())

    private var headAnimator: ObjectAnimator? = null

    /**
     * Whether the onset sound is currently being played (and the mouth animated).
     */
    private var isSoundPlaying = false

    override fun onCreate(savedInstanceState: Bundle?) {
        Log.i(TAG, "onCreate")
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_onset_sound)

        wordsCorrectlySelected = ArrayList<WordGson?>()

        emojiImageView = findViewById<View?>(R.id.emoji) as ImageView?

        progressBar = findViewById<View?>(R.id.progressBar) as ProgressBar?

        alt1CardView = findViewById<View?>(R.id.alt1CardView) as CardView?
        alt1ImageView = findViewById<View?>(R.id.alt1ImageView) as ImageView?

        alt2CardView = findViewById<View?>(R.id.alt2CardView) as CardView?
        alt2ImageView = findViewById<View?>(R.id.alt2ImageView) as ImageView?

        // Fetch words starting with one of the unlocked letter-sound correspondences

        // TODO: Only include the letter-sounds that the student has unlocked (see https://github.com/elimu-ai/herufi/issues/6).
        //  Until the unlocking mechanism exists, all available letter-sounds are treated as unlocked.
        val unlockedLetterSoundIds = ContentProviderUtil.getAllLetterSoundGsons(
            applicationContext,
            BuildConfig.CONTENT_PROVIDER_APPLICATION_ID
        ).mapNotNull { it.id }.toSet()
        Log.i(TAG, "unlockedLetterSoundIds.size: ${unlockedLetterSoundIds.size}")

        val allWordsByUsageCount = ContentProviderUtil.getAllWordGsons(
            applicationContext,
            BuildConfig.CONTENT_PROVIDER_APPLICATION_ID
        ).sortedByDescending { word ->
            word.usageCount ?: 0
        }
        Log.i(TAG, "allWordsByUsageCount.size: ${allWordsByUsageCount.size}")

        // Iterate through the sounds, most frequent first, and pick the most frequent word that
        // starts with each sound and has been used as an image label. Sounds without such a word
        // are skipped.
        val soundIdsByUsageCount = getSoundIdsByUsageCount()
        Log.i(TAG, "soundIdsByUsageCount.size: ${soundIdsByUsageCount.size}")

        val wordByOnsetSoundId: MutableMap<Long, WordGson> = mutableMapOf()
        val topSoundIds = soundIdsByUsageCount.take(MAX_WORDS)
        for (word in allWordsByUsageCount) {
            // Stop as soon as each of the most frequent sounds has a word
            if (topSoundIds.all { it in wordByOnsetSoundId }) {
                break
            }

            val wordId = word.id ?: continue

            // Check for images first, since this is cheaper than loading the onset letter-sound
            val imageGsons = ContentProviderUtil.getImageGsons(
                wordId,
                applicationContext,
                BuildConfig.CONTENT_PROVIDER_APPLICATION_ID
            )
            if (imageGsons.isEmpty()) {
                continue
            }

            // The onset sound of a word is the first sound of its first letter-sound
            val onsetLetterSound = getOnsetLetterSound(wordId) ?: continue
            if (onsetLetterSound.id !in unlockedLetterSoundIds) {
                continue
            }
            val onsetSoundId = onsetLetterSound.sounds?.firstOrNull()?.id ?: continue
            if (onsetSoundId in wordByOnsetSoundId) {
                continue
            }

            wordByOnsetSoundId[onsetSoundId] = word
            onsetLetterSoundByWordId[wordId] = onsetLetterSound
        }

        wordsWithImage = soundIdsByUsageCount
            .mapNotNull { wordByOnsetSoundId[it] }
            .take(MAX_WORDS)
            .toMutableList()
        Log.i(TAG, "wordsWithImage: ${wordsWithImage.map { it.text }}")
        Log.i(TAG, "wordsWithImage.size: ${wordsWithImage.size}")
    }

    override fun onStart() {
        Log.i(TAG, "onStart")
        super.onStart()

        // Each task needs two different words to choose between
        if (wordsWithImage.size < 2) {
            Log.w(TAG, "Not enough words with images to create a task")
            Toast.makeText(applicationContext, "Not enough words with images", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        // Animate subtle head movements
        headAnimator = ObjectAnimator.ofFloat(emojiImageView, "rotation", 2f).apply {
            setDuration(1000)
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            start()
        }

        loadNextTask()
    }

    override fun onStop() {
        Log.i(TAG, "onStop")
        super.onStop()

        // Cancel the pending events of the current task. It will be restarted in onStart().
        handler.removeCallbacksAndMessages(null)
        headAnimator?.cancel()
    }

    private fun loadNextTask() {
        Log.i(TAG, "loadNextTask")

        val alt1CardView = alt1CardView!!
        val alt1ImageView = alt1ImageView!!
        val alt2CardView = alt2CardView!!
        val alt2ImageView = alt2ImageView!!

        // Prevent clicks until the sound and both words have been presented
        alt1CardView.setOnClickListener(null)
        alt2CardView.setOnClickListener(null)
        emojiImageView?.setOnClickListener(null)
        isSoundPlaying = false

        if (wordsCorrectlySelected!!.size == wordsWithImage.size) {
            // TODO: show congratulations page
            finish()
            return
        }

        val progress = (wordsCorrectlySelected!!.size * 100) / wordsWithImage.size
        ObjectAnimator.ofInt(progressBar, "progress", progress).apply {
            setDuration(1000)
            start()
        }

        // The word whose onset sound will be played
        val targetWord = wordsWithImage[wordsCorrectlySelected!!.size]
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

        val targetCard = createCard(targetWord)
        val distractorCard = createCard(distractorWord)

        // Randomize which of the two cards is the correct one
        val isAlt1Correct = Math.random() > .5
        val alt1Card = if (isAlt1Correct) targetCard else distractorCard
        val alt2Card = if (isAlt1Correct) distractorCard else targetCard

        alt1CardView.setCardBackgroundColor(alt1Card.backgroundColor)
        alt1ImageView.setImageBitmap(alt1Card.bitmap)
        alt2CardView.setCardBackgroundColor(alt2Card.backgroundColor)
        alt2ImageView.setImageBitmap(alt2Card.bitmap)
        setBorderColor(alt1CardView, alt1Card.borderColor)
        setBorderColor(alt2CardView, alt2Card.borderColor)

        alt1CardView.visibility = View.VISIBLE
        alt2CardView.visibility = View.VISIBLE
        val swingAnimation = AnimationUtils.loadAnimation(applicationContext, R.anim.anim_swing_up_left)
        alt1CardView.startAnimation(swingAnimation)
        alt2CardView.startAnimation(swingAnimation)
        MediaPlayerHelper.play(applicationContext, R.raw.shuffle_cards)

        val correctCardView = if (isAlt1Correct) alt1CardView else alt2CardView
        val correctCard = if (isAlt1Correct) alt1Card else alt2Card
        val incorrectCardView = if (isAlt1Correct) alt2CardView else alt1CardView
        // Always play the left card first, and then the right card, so that the order does not reveal the answer
        val firstWordToPlay = alt1Card
        val secondWordToPlay = alt2Card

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

        val pauseBeforePlayingSound = 2500L

        // 1. "Which word begins with this sound?"
        handler.postDelayed({
            TtsHelper.speak(applicationContext, getString(R.string.which_word_begins_with_this_sound))

            // 2. Play the sound, and animate the mouth of the emoji
            handler.postDelayed({
                playSoundAndAnimateMouth(onsetIpa, onsetVisemes)

                // 3. Play the first word
                handler.postDelayed({
                    playWord(firstWordToPlay.word)
                    pulseCard(if (firstWordToPlay === alt1Card) alt1CardView else alt2CardView)

                    // 4. Play the second word, and enable selection
                    handler.postDelayed({
                        playWord(secondWordToPlay.word)
                        pulseCard(if (secondWordToPlay === alt1Card) alt1CardView else alt2CardView)

                        val wordsPresented = listOf(alt1Card.word, alt2Card.word)

                        // Let the student hear the sound (and see the mouth) again by pressing the character
                        emojiImageView?.setOnClickListener {
                            Log.i(TAG, "emoji onClick")
                            playSoundAndAnimateMouth(onsetIpa, onsetVisemes)
                        }

                        correctCardView.setOnClickListener {
                            Log.i(TAG, "correct card onClick")
                            reportAssessmentEvent(
                                targetWord = targetWord,
                                selectedWord = targetWord,
                                wordsPresented = wordsPresented
                            )
                            onCorrectCardSelected(
                                correctCardView,
                                incorrectCardView,
                                correctCard
                            )
                        }
                        incorrectCardView.setOnClickListener {
                            Log.i(TAG, "incorrect card onClick")
                            reportAssessmentEvent(
                                targetWord = targetWord,
                                selectedWord = distractorWord,
                                wordsPresented = wordsPresented
                            )
                            MediaPlayerHelper.play(applicationContext, R.raw.alternative_incorrect)
                            incorrectCardView.startAnimation(
                                AnimationUtils.loadAnimation(applicationContext, R.anim.anim_shake)
                            )
                        }
                    }, 2000)
                }, 2000)
            }, pauseBeforePlayingSound)
        }, 1000)
    }

    private fun onCorrectCardSelected(
        correctCardView: CardView,
        incorrectCardView: CardView,
        correctCard: Card
    ) {
        Log.i(TAG, "onCorrectCardSelected")

        MediaPlayerHelper.play(applicationContext, R.raw.alternative_correct)
        correctCardView.setCardBackgroundColor(withAlpha(correctCard.backgroundColor, 100))

        wordsCorrectlySelected!!.add(correctCard.word)

        // Prevent further clicks
        correctCardView.setOnClickListener(null)
        incorrectCardView.setOnClickListener(null)
        emojiImageView?.setOnClickListener(null)

        handler.postDelayed({
            val disappearAnimation =
                AnimationUtils.loadAnimation(applicationContext, R.anim.anim_disappear_left)
            alt1CardView?.startAnimation(disappearAnimation)
            alt2CardView?.startAnimation(disappearAnimation)
            MediaPlayerHelper.play(applicationContext, R.raw.swipe_cards)

            // Wait for the cards to disappear before loading the next task
            handler.postDelayed({
                loadNextTask()
            }, disappearAnimation.duration)
        }, 2000)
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
            context = applicationContext,
            analyticsApplicationId = BuildConfig.ANALYTICS_APPLICATION_ID
        )
    }

    /**
     * A picture card, showing one of the images that is labeled by [word].
     */
    private class Card(
        val word: WordGson,
        val bitmap: Bitmap?,
        val backgroundColor: Int,
        val borderColor: Int?
    )

    private fun createCard(word: WordGson): Card {
        val imageGsons = ContentProviderUtil.getImageGsons(
            word.id,
            applicationContext,
            BuildConfig.CONTENT_PROVIDER_APPLICATION_ID
        )
        val imageGson = imageGsons.randomOrNull()
        val bitmap = imageGson?.let { loadBitmap(it) }
        return Card(
            word = word,
            bitmap = bitmap,
            backgroundColor = getDominantColor(bitmap, 20),
            borderColor = parseDominantColor(imageGson?.dominantColor)
        )
    }

    /**
     * Draws a border around the card, on top of its picture. No border is drawn if [color] is
     * `null`. (`CardView` has no stroke attribute, so the border is drawn as its foreground.)
     */
    private fun setBorderColor(cardView: CardView, color: Int?) {
        cardView.foreground = color?.let {
            GradientDrawable().apply {
                cornerRadius = cardView.radius
                setStroke((CARD_BORDER_WIDTH_DP * resources.displayMetrics.density).toInt(), it)
            }
        }
    }

    /**
     * Loads the image file through the Content Provider application.
     */
    private fun loadBitmap(imageGson: ImageGson): Bitmap? {
        val imageUri =
            "content://${BuildConfig.CONTENT_PROVIDER_APPLICATION_ID}.provider.image_provider/images/${imageGson.id}".toUri()
        Log.i(TAG, "imageUri: $imageUri")
        return try {
            contentResolver.openInputStream(imageUri)?.use { BitmapFactory.decodeStream(it) }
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
            return Color.argb(alpha, 103, 58, 183)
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
                if (Color.alpha(pixel) < 128) {
                    continue
                }
                red += Color.red(pixel)
                green += Color.green(pixel)
                blue += Color.blue(pixel)
                count++
            }
        }
        if (count == 0L) {
            return Color.argb(alpha, 103, 58, 183)
        }
        return Color.argb(alpha, (red / count).toInt(), (green / count).toInt(), (blue / count).toInt())
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }

    /**
     * Returns the IDs of all sounds, ordered by their usage count (most frequent first).
     */
    private fun getSoundIdsByUsageCount(): List<Long> {
        // The Content Provider returns the sounds ordered by their usage count
        val soundsUri =
            "content://${BuildConfig.CONTENT_PROVIDER_APPLICATION_ID}.provider.sound_provider/sounds".toUri()
        val cursor = contentResolver.query(soundsUri, null, null, null, null) ?: return emptyList()
        val soundIds = mutableListOf<Long>()
        cursor.use {
            val idColumnIndex = it.getColumnIndexOrThrow("id")
            while (it.moveToNext()) {
                soundIds.add(it.getLong(idColumnIndex))
            }
        }
        return soundIds
    }

    /**
     * Returns the first letter-sound of the given word, or `null` if it has none.
     */
    private fun getOnsetLetterSound(wordId: Long): LetterSoundGson? {
        val letterSoundsUri =
            "content://${BuildConfig.CONTENT_PROVIDER_APPLICATION_ID}.provider.letter_sound_provider/letter_sounds/by-word-id/$wordId".toUri()
        val cursor = contentResolver.query(letterSoundsUri, null, null, null, null) ?: return null
        cursor.use {
            // The letter-sounds are ordered by their position in the word
            if (it.moveToFirst()) {
                return CursorToLetterSoundGsonConverter.getLetterSoundGson(
                    it,
                    applicationContext,
                    BuildConfig.CONTENT_PROVIDER_APPLICATION_ID
                )
            }
        }
        return null
    }

    /**
     * Plays the sound and, at the same time, animates the mouth of the emoji. Ignored while a
     * previous playback is still in progress, so that repeated presses don't overlap.
     */
    private fun playSoundAndAnimateMouth(ipaValue: String?, visemes: List<Viseme>) {
        if (isSoundPlaying) {
            Log.i(TAG, "Sound is already playing")
            return
        }
        isSoundPlaying = true

        playSound(ipaValue)
        animateMouth(visemes)

        handler.postDelayed({
            isSoundPlaying = false
        }, maxOf(visemes.size, 1) * MOUTH_ANIMATION_DURATION_MS)
    }

    /**
     * Animates the mouth of the emoji, showing one [Viseme] after the other. Nothing is animated
     * if the sound has no visemes.
     */
    private fun animateMouth(visemes: List<Viseme>) {
        visemes.forEachIndexed { index, viseme ->
            handler.postDelayed({
                Log.i(TAG, "Animating viseme: $viseme")
                emojiImageView?.setImageDrawable(getDrawable(viseme.mouthDrawableResId))
                (emojiImageView?.drawable as? AnimatedVectorDrawable)?.start()
            }, index * MOUTH_ANIMATION_DURATION_MS)
        }
    }

    private fun pulseCard(cardView: CardView) {
        ObjectAnimator.ofFloat(
            cardView,
            "cardElevation",
            cardView.cardElevation,
            cardView.cardElevation + 10,
            cardView.cardElevation
        ).apply {
            setDuration(1000)
            start()
        }
    }

    private fun playSound(ipaValue: String?) {
        Log.i(TAG, "playSound")

        TtsHelper.speakSound(applicationContext, ipaValue)
    }

    private fun playWord(word: WordGson) {
        Log.i(TAG, "playWord")

        // Look up corresponding Audio recording
        Log.d(TAG, "Looking up \"" + word.text + "\"")
        // TODO: Play the audio recording of the word once the Content Provider exposes it.
        //  Until then, fall back to TTS.
        TtsHelper.speak(applicationContext, word.text)
    }

    companion object {
        /**
         * The number of tasks (words) in one session.
         */
        private const val MAX_WORDS = 10

        private const val CARD_BORDER_WIDTH_DP = 4

        /**
         * How long it takes the mouth to move from neutral to the shape of a viseme, and back
         * (2 x 500 ms, see the `u1f603_mouth_*` animators).
         */
        private const val MOUTH_ANIMATION_DURATION_MS = 1000L
    }
}
