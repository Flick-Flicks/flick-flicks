package app.flickflicks.ui.swipe

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flickflicks.R
import app.flickflicks.model.Movie
import app.flickflicks.model.SwipeChoice
import app.flickflicks.ui.components.FilmBackButton
import app.flickflicks.ui.theme.FlickColors
import app.flickflicks.ui.theme.FlickType

private data class PendingVote(val deck: List<Movie>, val choice: SwipeChoice)

@Composable
fun SwipeScreen(
    movies: List<Movie>,
    votes: Set<Long>?,
    busy: Boolean,
    error: String?,
    onBack: () -> Unit,
    round: Int = 1,
    totalVotes: Int = 0,
    memberCount: Int = 0,
    onSyncRetry: (() -> Unit)? = null,
    onVote: (Long, SwipeChoice) -> Unit,
) {
    var pending by remember(movies) { mutableStateOf<PendingVote?>(null) }
    val remaining = remember(movies, votes) { movies.filterNot { it.movieId in votes.orEmpty() } }
    val deck = pending?.deck ?: if (votes == null) emptyList() else remaining.take(3)
    val front = deck.firstOrNull()
    val confirmed = pending?.deck?.first()?.movieId in votes.orEmpty()
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(pending, confirmed, busy, error) {
        if (!confirmed && !busy && error != null) pending = null
    }

    Column(
        Modifier.fillMaxSize().background(FlickColors.Burgundy).safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 24.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FilmBackButton(onBack, color = FlickColors.White)
            if (onSyncRetry != null) {
                TextButton(onClick = onSyncRetry) {
                    Text(stringResource(R.string.lobby_retry_sync), color = FlickColors.White, fontSize = 13.sp)
                }
            }
            if (front != null) {
                val position = movies.indexOfFirst { it.movieId == front.movieId } + 1
                val counter = stringResource(R.string.swipe_position, position, movies.size)
                Text(
                    if (round == 2) stringResource(R.string.night_round_two, counter) else counter,
                    color = FlickColors.White,
                    fontFamily = FlickType.Body,
                    fontSize = 14.sp,
                )
            }
        }
        if (front == null) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                SwipeWaiting(votes != null, error, totalVotes, movies.size * memberCount)
            }
            return@Column
        }
        val enabled = votes != null && !busy && pending == null
        val decide: (SwipeChoice) -> Unit = { choice ->
            if (!busy && pending == null && front.movieId !in votes.orEmpty()) {
                pending = PendingVote(deck, choice)
                haptic.performHapticFeedback(HapticFeedbackType.GestureEnd)
                onVote(front.movieId, choice)
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val cardHeight = minOf(478.dp, maxHeight - 56.dp, (maxWidth - 58.dp) * 478f / 324f).coerceAtLeast(1.dp)
            key(front.movieId) {
                SwipeDeck(
                    deck = deck,
                    enabled = enabled,
                    choice = pending?.choice,
                    confirmed = confirmed,
                    onDecide = decide,
                    onExit = { pending = null },
                    modifier = Modifier.size(cardHeight * 324f / 478f, cardHeight),
                )
            }
        }
        if (error != null) {
            Text(
                error, Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                color = FlickColors.White, textAlign = TextAlign.Center,
            )
        }
        VoteControls(enabled, pending?.choice, decide, Modifier.padding(top = 5.dp, bottom = 18.dp))
    }
}

@Composable
private fun SwipeWaiting(voted: Boolean, error: String?, total: Int, expected: Int) {
    Column(
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when {
            error != null -> Text(error, color = FlickColors.White, textAlign = TextAlign.Center)
            voted -> {
                Text(stringResource(R.string.swipe_waiting_title), color = FlickColors.White, fontFamily = FlickType.Display, fontSize = 43.sp)
                if (expected > 0) {
                    val count = total.coerceIn(0, expected)
                    val progress by animateFloatAsState(count.toFloat() / expected, label = "All votes")
                    LinearProgressIndicator(
                        progress = { progress }, modifier = Modifier.fillMaxWidth(),
                        color = FlickColors.SwipePink, trackColor = FlickColors.White.copy(alpha = .18f),
                    )
                    Text(stringResource(R.string.night_progress, count, expected), color = FlickColors.White)
                }
                Text(stringResource(R.string.swipe_waiting_message), Modifier.fillMaxWidth(), color = FlickColors.White, textAlign = TextAlign.Center)
            }
            else -> CircularProgressIndicator(color = FlickColors.White)
        }
    }
}
