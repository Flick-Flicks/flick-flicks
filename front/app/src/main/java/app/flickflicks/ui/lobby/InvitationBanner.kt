package app.flickflicks.ui.lobby

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flickflicks.R
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay

import app.flickflicks.ui.components.FilmButton
import app.flickflicks.ui.theme.FlickColors
import app.flickflicks.ui.theme.FlickType

internal data class BannerNotice(val id: String, val title: String, val body: String)

@Composable
internal fun InvitationBannerHost(
    invitation: BannerNotice?,
    busy: Boolean,
    error: String?,
    onRespond: (String, Boolean) -> Unit,
    onDismiss: (String) -> Unit,
) {
    LaunchedEffect(invitation?.id) {
        if (invitation != null) {
            delay(4800) // Leave time for the exit animation within five seconds.
            onDismiss(invitation.id)
        }
    }
    AnimatedContent(
        targetState = invitation,
        contentKey = { it?.id },
        modifier = Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.TopCenter,
        transitionSpec = {
            ((slideInVertically(tween(220)) { -it } + fadeIn(tween(150))) togetherWith
                (slideOutVertically(tween(150)) { -it } + fadeOut(tween(110))))
                .using(SizeTransform(clip = false))
        },
        label = "Lobby invitation",
    ) { item ->
        if (item != null) {
            val current = invitation?.id == item.id
            val enabled = current && !busy
            Surface(
                modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                    .then(if (current) Modifier.testTag("invitation-banner") else Modifier.clearAndSetSemantics {}),
                color = FlickColors.LobbyCard,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, FlickColors.LobbyBorder),
                shadowElevation = 6.dp,
            ) {
                Column(Modifier.padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(painterResource(R.drawable.ic_notification), null, Modifier.size(26.dp), tint = FlickColors.Burgundy)
                        Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
                            Text(item.title, color = FlickColors.Ink, fontFamily = FlickType.Display, fontSize = 24.sp,
                                lineHeight = 27.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(item.body,
                                color = FlickColors.LobbyMuted, fontFamily = FlickType.Body, fontSize = 14.sp)
                        }
                        val dismissLabel = stringResource(R.string.invitation_banner_later)
                        IconButton(
                            onClick = { onDismiss(item.id) }, enabled = enabled,
                            modifier = Modifier.testTag("dismiss-invitation-banner").semantics { contentDescription = dismissLabel },
                        ) {
                            Canvas(Modifier.size(14.dp)) {
                                drawLine(FlickColors.LobbyMuted, Offset.Zero, Offset(size.width, size.height), 1.6.dp.toPx(), StrokeCap.Round)
                                drawLine(FlickColors.LobbyMuted, Offset(size.width, 0f), Offset(0f, size.height), 1.6.dp.toPx(), StrokeCap.Round)
                            }
                        }
                    }
                    if (current && error != null) LobbyError(error, Modifier.padding(top = 5.dp))
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp, end = 6.dp), horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { onRespond(item.id, false) }, enabled = enabled) {
                            Text(stringResource(R.string.lobby_invitation_decline))
                        }
                        FilmButton(stringResource(R.string.invitation_banner_accept), { onRespond(item.id, true) },
                            Modifier.padding(start = 8.dp), enabled = enabled, height = 48.dp)
                    }
                }
            }
        }
    }
}
