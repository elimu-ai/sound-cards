package ai.elimu.soundcards.task

import ai.elimu.soundcards.R
import ai.elimu.soundcards.ui.theme.SoundCardsTheme
import ai.elimu.soundcards.util.mouthDrawableResId
import android.graphics.drawable.AnimatedVectorDrawable
import android.widget.ImageView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val CardMaxWidth = 256.dp
private const val CARD_ASPECT_RATIO = 256f / 384f
private val CardCornerRadius = 48.dp
private val CardsPadding = 20.dp

/**
 * The elevation of a card at rest, and how much higher it is lifted when it is pulsed.
 */
private const val CARD_BASE_ELEVATION = 2f
private const val CARD_PULSE_ELEVATION = 10f

/**
 * The cards swing up from below with a slight rotation when a task starts.
 */
private const val SWING_DURATION_MS = 500
private const val SWING_START_DEGREES = 25f

private const val CARD_REST_ROTATION_DEGREES = 5f

/**
 * Distances are relative to the width of the area that contains the two cards.
 */
private const val EXIT_DISTANCE_FRACTION = 1.1f
private const val SHAKE_DISTANCE_FRACTION = 0.1f

/**
 * The opacity of a correctly selected card (out of 255).
 */
private const val SELECTED_CARD_ALPHA = 100 / 255f

private const val HEAD_ROTATION_DEGREES = 2f

private val ProgressBarHeight = 20.dp
private val ProgressBarCornerRadius = 10.dp
private val ProgressBarTrackColor = Color(0xCCCCCCCC)

@Composable
fun OnsetSoundScreen(viewModel: OnsetSoundViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleStartEffect(viewModel) {
        viewModel.onStart()
        onStopOrDispose {
            viewModel.onStop()
        }
    }

    OnsetSoundContent(
        uiState = uiState,
        onMouthClick = viewModel::onMouthClicked,
        onCardClick = viewModel::onCardClicked
    )
}

@Composable
fun OnsetSoundContent(
    uiState: OnsetSoundUiState,
    onMouthClick: () -> Unit,
    onCardClick: (CardSide) -> Unit,
    modifier: Modifier = Modifier
) {
    val horizontalMargin = dimensionResource(R.dimen.activity_horizontal_margin)
    val verticalMargin = dimensionResource(R.dimen.activity_vertical_margin)
    val task = uiState.task

    Box(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = horizontalMargin, vertical = verticalMargin),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = CardMaxWidth * 2 + CardsPadding * 2 + horizontalMargin),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MouthEmoji(
                mouth = uiState.mouth,
                enabled = task?.phase == TaskPhase.AWAITING_ANSWER,
                onClick = onMouthClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(dimensionResource(R.dimen.emoji_height))
            )

            Spacer(modifier = Modifier.height(verticalMargin))

            TaskProgressBar(
                progress = uiState.progress,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(verticalMargin))

            CardsRow(
                task = task,
                spacing = horizontalMargin,
                onCardClick = onCardClick
            )
        }
    }
}

/**
 * The character that makes the mouth shape of the sound. Pressing it plays the sound again.
 *
 * The mouth is animated with the `animated_emoji_u1f603_mouth_*` [AnimatedVectorDrawable]s.
 */
@Composable
private fun MouthEmoji(
    mouth: MouthUiState,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Animate subtle head movements
    val headRotation by rememberInfiniteTransition(label = "head").animateFloat(
        initialValue = 0f,
        targetValue = HEAD_ROTATION_DEGREES,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "headRotation"
    )

    Box(
        modifier = modifier.clickable(
            enabled = enabled,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        )
    ) {
        AndroidView(
            factory = { context ->
                ImageView(context).apply {
                    setImageResource(R.drawable.animated_emoji_u1f603_mouth_e2)
                }
            },
            update = { imageView ->
                val viseme = mouth.viseme
                if (viseme != null) {
                    val drawable = ContextCompat.getDrawable(imageView.context, viseme.mouthDrawableResId)
                    imageView.setImageDrawable(drawable)
                    (drawable as? AnimatedVectorDrawable)?.start()
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = headRotation }
        )
    }
}

@Composable
private fun TaskProgressBar(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 1000),
        label = "progress"
    )
    val shape = RoundedCornerShape(ProgressBarCornerRadius)

    Box(
        modifier = modifier
            .height(ProgressBarHeight)
            .clip(shape)
            .background(ProgressBarTrackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                .clip(shape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
        )
    }
}

private fun Modifier.cardSize(): Modifier = this
    .widthIn(max = CardMaxWidth)
    .aspectRatio(CARD_ASPECT_RATIO)

@Composable
private fun CardsRow(
    task: TaskUiState?,
    spacing: Dp,
    onCardClick: (CardSide) -> Unit,
    modifier: Modifier = Modifier
) {
    // The distances that the cards move are relative to the size of this area
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { containerSize = it }
            .padding(CardsPadding),
        horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally)
    ) {
        if (task == null) {
            // Reserve the space of the cards until the first task has been loaded
            Spacer(modifier = Modifier.weight(1f, fill = false).cardSize())
            Spacer(modifier = Modifier.weight(1f, fill = false).cardSize())
        } else {
            val isAnswerEnabled = task.phase == TaskPhase.AWAITING_ANSWER

            PictureCard(
                card = task.leftCard,
                taskId = task.id,
                phase = task.phase,
                restingRotation = -CARD_REST_ROTATION_DEGREES,
                containerSize = { containerSize },
                enabled = isAnswerEnabled,
                onClick = { onCardClick(CardSide.LEFT) },
                modifier = Modifier.weight(1f, fill = false)
            )
            PictureCard(
                card = task.rightCard,
                taskId = task.id,
                phase = task.phase,
                restingRotation = CARD_REST_ROTATION_DEGREES,
                containerSize = { containerSize },
                enabled = isAnswerEnabled,
                onClick = { onCardClick(CardSide.RIGHT) },
                modifier = Modifier.weight(1f, fill = false)
            )
        }
    }
}

/**
 * A picture card, showing one of the images that is labeled by a word.
 *
 * @param taskId The animations are restarted for each new task.
 * @param containerSize The size of the area that contains both cards.
 */
@Composable
private fun PictureCard(
    card: CardUiState,
    taskId: Int,
    phase: TaskPhase,
    restingRotation: Float,
    containerSize: () -> IntSize,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 0 -> 1 when the card swings into view
    val swing = remember(taskId) { Animatable(0f) }
    // 0 -> 1 when the card disappears to the left
    val exit = remember(taskId) { Animatable(0f) }
    // Horizontal offset when the card is incorrectly pressed
    val shake = remember(taskId) { Animatable(0f) }
    val elevation = remember(taskId) { Animatable(CARD_BASE_ELEVATION) }

    LaunchedEffect(taskId) {
        swing.animateTo(1f, tween(durationMillis = SWING_DURATION_MS, easing = EaseIn))
    }

    LaunchedEffect(taskId, phase) {
        if (phase == TaskPhase.EXITING) {
            exit.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = OnsetSoundViewModel.EXIT_ANIMATION_DURATION_MS.toInt(),
                    easing = EaseInOut
                )
            )
        }
    }

    // Lift the card when its word is played
    LaunchedEffect(taskId, card.pulseCount) {
        if (card.pulseCount > 0) {
            elevation.animateTo(
                CARD_BASE_ELEVATION + CARD_PULSE_ELEVATION,
                tween(durationMillis = 500, easing = EaseInOut)
            )
            elevation.animateTo(
                CARD_BASE_ELEVATION,
                tween(durationMillis = 500, easing = EaseInOut)
            )
        }
    }

    LaunchedEffect(taskId, card.shakeCount) {
        if (card.shakeCount > 0) {
            shake.animateTo(-SHAKE_DISTANCE_FRACTION, tween(durationMillis = 500))
            shake.animateTo(SHAKE_DISTANCE_FRACTION, tween(durationMillis = 400))
            shake.animateTo(0f, tween(durationMillis = 300))
        }
    }

    val backgroundColor = if (card.isCorrectlySelected) {
        card.backgroundColor.copy(alpha = SELECTED_CARD_ALPHA)
    } else {
        card.backgroundColor
    }

    Card(
        modifier = modifier
            .cardSize()
            .graphicsLayer {
                val container = containerSize()
                transformOrigin = TransformOrigin(0f, 0f)
                alpha = swing.value
                rotationZ = SWING_START_DEGREES * (1f - swing.value)
                translationX = (shake.value - EXIT_DISTANCE_FRACTION * exit.value) * container.width
                translationY = (1f - swing.value) * container.height
            }
            .graphicsLayer { rotationZ = restingRotation }
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        shape = RoundedCornerShape(CardCornerRadius),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        elevation = CardDefaults.cardElevation(defaultElevation = elevation.value.dp)
    ) {
        val image = card.image
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Preview(widthDp = 640, heightDp = 640, showBackground = true)
@Composable
private fun OnsetSoundContentPreview() {
    SoundCardsTheme {
        OnsetSoundContent(
            uiState = OnsetSoundUiState(
                progress = 0.3f,
                task = TaskUiState(
                    id = 1,
                    leftCard = CardUiState(image = null, backgroundColor = Color(0x33673AB7)),
                    rightCard = CardUiState(image = null, backgroundColor = Color(0x33FF9800)),
                    phase = TaskPhase.AWAITING_ANSWER
                )
            ),
            onMouthClick = {},
            onCardClick = {}
        )
    }
}
