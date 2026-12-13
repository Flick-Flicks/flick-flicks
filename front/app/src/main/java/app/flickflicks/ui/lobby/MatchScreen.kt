package app.flickflicks.ui.lobby

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import app.flickflicks.R
import app.flickflicks.model.Group
import app.flickflicks.model.MatchAvailability
import app.flickflicks.model.Movie
import app.flickflicks.model.WatchProvider
import app.flickflicks.ui.components.FilmButton
import app.flickflicks.ui.components.FilmButtonStyle
import app.flickflicks.ui.swipe.FilmPoster
import app.flickflicks.ui.theme.FlickColors
import app.flickflicks.ui.theme.FlickType

@Composable
fun MatchScreen(
    group: Group,
    availability: MatchAvailability?,
    busy: Boolean,
    error: String?,
    onBack: () -> Unit,
    onRetryAvailability: () -> Unit,
) {
    val movie = group.matchedMovie
    LobbyPage(onBack = onBack, centered = false) {
        Column(
            Modifier.widthIn(max = LobbyWidth).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LobbyHeadline(
                stringResource(R.string.lobby_match_title),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                size = 48.sp,
            )
            if (movie != null) {
                MatchPoster(group.id, movie)
                Text(
                    movie.title,
                    color = FlickColors.Ink,
                    fontFamily = FlickType.Display,
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    textAlign = TextAlign.Center,
                )
                if (movie.overview.isNotBlank()) LobbyBody(movie.overview)
            }
            if (availability != null) {
                WatchAvailability(availability)
            } else if (busy || error == null) {
                LobbyBody(stringResource(R.string.lobby_match_loading))
            }
            LobbyError(error)
            if (error != null && availability == null) {
                FilmButton(
                    stringResource(R.string.lobby_retry), onRetryAvailability, Modifier.fillMaxWidth(),
                    FilmButtonStyle.Outline, enabled = !busy,
                )
            }
            FilmButton(stringResource(R.string.night_back), onBack, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun MatchPoster(groupId: String, movie: Movie) {
    var revealed by rememberSaveable(groupId, movie.movieId) { mutableStateOf(false) }
    val aperture = remember(groupId, movie.movieId) { Animatable(if (revealed) 1f else 0f) }
    LaunchedEffect(aperture) {
        if (!revealed) {
            aperture.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
            revealed = true
        }
    }
    Box(
        Modifier.width(174.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(15.dp))
            .background(FlickColors.Burgundy)
            .drawWithContent {
                drawContent()
                val shutterHeight = size.height * (1f - aperture.value) / 2
                if (shutterHeight > 0f) {
                    val shutter = Size(size.width, shutterHeight)
                    drawRect(FlickColors.Burgundy, size = shutter)
                    drawRect(FlickColors.Burgundy, Offset(0f, size.height - shutterHeight), shutter)
                }
            },
    ) {
        FilmPoster(movie, Modifier.fillMaxSize().graphicsLayer {
            scaleX = 1f + .06f * (1f - aperture.value)
            scaleY = scaleX
        }, announce = false)
    }
}

@Composable
private fun WatchAvailability(availability: MatchAvailability) {
    LobbySubheading(stringResource(R.string.lobby_match_availability, availability.region))
    if (availability.providers.isEmpty()) LobbyBody(stringResource(R.string.lobby_match_no_offers))
    availability.providers.groupBy(WatchProvider::type).forEach { (type, offers) ->
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            offerLabel(type)?.let { LobbySubheading(stringResource(it)) }
            FlowRow(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                offers.distinctBy { it.name }.forEach { provider ->
                    Text(
                        provider.name,
                        Modifier.background(FlickColors.White, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        color = FlickColors.Burgundy, fontSize = 14.sp,
                    )
                }
            }
        }
    }
    availability.attribution?.takeIf(String::isNotBlank)?.let { LobbyBody(it) }

    val link = availability.link?.takeIf { it.toUri().scheme == "https" } ?: return
    val uriHandler = LocalUriHandler.current
    var linkFailed by rememberSaveable(link) { mutableStateOf(false) }
    FilmButton(
        text = stringResource(R.string.lobby_match_open_offers),
        onClick = {
            linkFailed = try {
                uriHandler.openUri(link)
                false
            } catch (_: IllegalArgumentException) {
                true
            }
        },
        modifier = Modifier.fillMaxWidth(),
        style = FilmButtonStyle.Outline,
    )
    if (linkFailed) LobbyError(stringResource(R.string.lobby_match_open_error))
}

@StringRes
private fun offerLabel(type: String): Int? = when (type) {
    "flatrate" -> R.string.lobby_offer_subscription
    "free" -> R.string.lobby_offer_free
    "ads" -> R.string.lobby_offer_ads
    "rent" -> R.string.lobby_offer_rental
    "buy" -> R.string.lobby_offer_purchase
    else -> null
}
