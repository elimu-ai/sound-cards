package ai.elimu.soundcards.task

import ai.elimu.model.v2.enums.content.sound.Viseme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap

/**
 * Which of the two picture cards. The correct answer is randomly placed on either side.
 */
enum class CardSide { LEFT, RIGHT }

/**
 * The steps of one task (one target word), in the order they occur.
 */
enum class TaskPhase {
    /**
     * The cards are shown, and the question, the sound and the two words are played.
     * The student cannot answer yet.
     */
    PRESENTING,

    /**
     * The student can press one of the cards, or the character (to hear the sound again).
     */
    AWAITING_ANSWER,

    /**
     * The correct card was pressed. Waiting for the cards to disappear.
     */
    ANSWERED,

    /**
     * The cards are disappearing, before the next task is loaded.
     */
    EXITING
}

@Immutable
data class CardUiState(
    /**
     * One of the images labeled by the word. Can be `null` if the image failed to load.
     */
    val image: ImageBitmap?,

    /**
     * The (translucent) average color of the [image].
     */
    val backgroundColor: Color,

    /**
     * Whether this is the correct card, and the student has pressed it.
     */
    val isCorrectlySelected: Boolean = false,

    /**
     * Incremented each time the card should be pulsed, i.e. when its word is played.
     */
    val pulseCount: Int = 0,

    /**
     * Incremented each time the card should be shaken, i.e. when it is incorrectly pressed.
     */
    val shakeCount: Int = 0
)

@Immutable
data class TaskUiState(
    /**
     * Unique for each task. Used for restarting the animations of the cards.
     */
    val id: Int,
    val leftCard: CardUiState,
    val rightCard: CardUiState,
    val phase: TaskPhase
)

@Immutable
data class MouthUiState(
    /**
     * The mouth shape to animate. `null` until the first sound has been played.
     */
    val viseme: Viseme? = null,

    /**
     * Incremented each time a viseme is shown, so that the same viseme can be animated twice in a row.
     */
    val animationCount: Int = 0
)

@Immutable
data class OnsetSoundUiState(
    /**
     * The share of tasks that have been completed, between 0 and 1.
     */
    val progress: Float = 0f,

    /**
     * The current task. `null` until the first task has been loaded.
     */
    val task: TaskUiState? = null,

    val mouth: MouthUiState = MouthUiState()
)

/**
 * One-time events that the screen cannot represent as state.
 */
sealed interface OnsetSoundEvent {
    data object NotEnoughWords : OnsetSoundEvent
    data object Finished : OnsetSoundEvent
}
