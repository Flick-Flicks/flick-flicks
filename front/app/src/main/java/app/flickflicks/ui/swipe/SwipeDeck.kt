package app.flickflicks.ui.swipe

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flickflicks.R
import app.flickflicks.model.Movie
import app.flickflicks.model.SwipeChoice
import app.flickflicks.ui.theme.FlickColors
import app.flickflicks.ui.theme.FlickType
import java.util.Locale
import kotlin.math.abs

private const val VoteThreshold = 0.26f
private const val ExitDistance = 1.65f

@Composable
internal fun SwipeDeck(
    deck: List<Movie>,
    enabled: Boolean,
    choice: SwipeChoice?,
    confirmed: Boolean,
    onDecide: (SwipeChoice) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSynopsis by remember(deck.first().movieId) { mutableStateOf(false) }
    var drag by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val decide by rememberUpdatedState(onDecide)
    val direction = when (choice) {
        SwipeChoice.LIKE -> 1f
        SwipeChoice.PASS -> -1f
        null -> 0f
    }
    val position by animateFloatAsState(
        targetValue = when {
            confirmed -> direction * ExitDistance
            choice != null -> direction * abs(drag).coerceIn(0.22f, 0.65f)
            dragging -> drag
            else -> 0f
        },
        animationSpec = when {
            confirmed -> tween(220, easing = FastOutLinearInEasing)
            dragging -> snap()
            else -> spring(dampingRatio = .85f, stiffness = 620f)
        },
        label = "Poster travel",
        finishedListener = { if (confirmed && abs(it) >= ExitDistance) onExit() },
    )

    Box(modifier) {
        for (index in deck.lastIndex downTo 1) {
            FilmPoster(
                deck[index],
                Modifier.fillMaxSize().graphicsLayer {
                    val progress = abs(position).coerceIn(0f, 1f)
                    val depth = index - progress
                    translationX = if (index == 1) -13.dp.toPx() * depth else (13 - 26 * progress).dp.toPx()
                    translationY = -16.dp.toPx() * depth
                    rotationZ = if (index == 1) -4f * depth else 4f - 8f * progress
                    scaleX = 1f - .045f * depth
                    scaleY = 1f - .025f * depth
                },
                announce = false,
            )
        }
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                translationX = position * size.width
                rotationZ = position.coerceIn(-1f, 1f) * 15f
                alpha = (2.2f - abs(position)).coerceIn(0f, 1f)
            }.clip(RoundedCornerShape(15.dp)).clickable(
                enabled = enabled,
                onClickLabel = stringResource(if (showSynopsis) R.string.night_hide_synopsis else R.string.night_synopsis),
            ) { showSynopsis = !showSynopsis }.pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = {
                        drag = 0f
                        dragging = true
                    },
                    onDragCancel = { dragging = false },
                    onDragEnd = {
                        dragging = false
                        when {
                            drag >= VoteThreshold -> decide(SwipeChoice.LIKE)
                            drag <= -VoteThreshold -> decide(SwipeChoice.PASS)
                        }
                    },
                ) { change, distance ->
                    change.consume()
                    drag = (drag + distance / size.width.coerceAtLeast(1)).coerceIn(-1f, 1f)
                }
            },
        ) {
            FilmPoster(deck.first(), Modifier.fillMaxSize())
            AnimatedVisibility(showSynopsis, enter = fadeIn(tween(180)), exit = fadeOut(tween(130))) {
                Synopsis(deck.first())
            }
            for (like in listOf(false, true)) {
                val alignment = if (like) Alignment.TopStart else Alignment.TopEnd
                val shape = RoundedCornerShape(6.dp)
                Text(
                    stringResource(if (like) R.string.swipe_like else R.string.swipe_pass).uppercase(Locale.ROOT),
                    Modifier.align(alignment).padding(18.dp).graphicsLayer {
                        val distance = if (like) position else -position
                        alpha = (distance / VoteThreshold).coerceIn(0f, 1f)
                        rotationZ = if (like) -7f else 7f
                    }.background(if (like) FlickColors.SwipePink else FlickColors.White, shape)
                        .border(2.dp, FlickColors.Ink, shape)
                        .padding(horizontal = 12.dp, vertical = 3.dp)
                        .clearAndSetSemantics {},
                    color = FlickColors.Ink, fontFamily = FlickType.Display, fontSize = 26.sp,
                )
            }
        }
    }
}

@Composable
private fun Synopsis(movie: Movie) {
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0x990F0909), Color(0xFF150B0B))))
            .verticalScroll(rememberScrollState())
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
    ) {
        Text(movie.title, color = FlickColors.White, fontFamily = FlickType.Display, fontSize = 32.sp, lineHeight = 36.sp)
        Text(
            movie.overview.ifBlank { stringResource(R.string.night_no_synopsis) },
            color = FlickColors.White, fontSize = 15.sp, lineHeight = 22.sp,
        )
    }
}
