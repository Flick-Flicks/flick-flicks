package app.flickflicks.ui.lobby

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flickflicks.R
import app.flickflicks.model.Connection
import app.flickflicks.model.Group
import app.flickflicks.ui.components.FilmButton
import app.flickflicks.ui.components.FilmButtonStyle
import app.flickflicks.ui.theme.FlickColors
import app.flickflicks.ui.theme.FlickType

@Composable
fun LandingScreen(
    groups: List<Group>,
    ownerUid: String,
    busy: Boolean,
    actionError: String?,
    onDeleteGroup: (String) -> Unit,
    pendingInvitations: Int,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    onFindFriends: () -> Unit,
    requests: List<Connection>,
    username: String,
    onSettings: () -> Unit,
    onOpenGroup: (String) -> Unit,
    groupsError: String?,
    onRetry: () -> Unit,
) {
    var showGroups by rememberSaveable { mutableStateOf(false) }
    LobbyPage(topContent = {
        TextButton(onFindFriends, Modifier.align(Alignment.TopStart).padding(start = 8.dp), enabled = !busy) {
            Text(if (requests.isNotEmpty()) stringResource(R.string.friends_shortcut, requests.size) else stringResource(R.string.friends_title))
        }
        Row(Modifier.align(Alignment.TopEnd).padding(end = 8.dp)) {
            if (groups.isNotEmpty()) {
                LobbyIconButton(LobbyIcon.Lobbies, stringResource(R.string.lobby_yours), { showGroups = true })
            }
            val label = stringResource(R.string.lobby_settings)
            IconButton(onSettings, Modifier.semantics { contentDescription = label }) {
                Box(Modifier.size(34.dp).background(FlickColors.Burgundy, CircleShape), contentAlignment = Alignment.Center) {
                    Text(username.take(1).uppercase(), color = FlickColors.White)
                }
            }
        }
    }) {
        Column(Modifier.widthIn(max = LobbyWidth).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            LobbyHeadline(stringResource(R.string.lobby_title))
            Spacer(Modifier.height(6.dp))
            LobbyBody(stringResource(R.string.lobby_description))
            Spacer(Modifier.height(32.dp))
            FilmButton(stringResource(R.string.lobby_create), onCreate, Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            FilmButton(stringResource(R.string.lobby_join), onJoin, Modifier.fillMaxWidth(), FilmButtonStyle.Outline)
            AnimatedVisibility(visible = pendingInvitations > 0) {
                if (pendingInvitations > 0) LobbyBody(
                    pluralStringResource(R.plurals.lobby_pending_invitations, pendingInvitations, pendingInvitations),
                    Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (groupsError != null) {
                LobbyError(groupsError, Modifier.padding(top = 16.dp))
                TextButton(onClick = onRetry) { Text(stringResource(R.string.lobby_retry)) }
            }
        }
    }
    if (showGroups) {
        MyLobbiesDialog(
            groups = groups, ownerUid = ownerUid, busy = busy, actionError = actionError,
            onOpen = { id -> showGroups = false; onOpenGroup(id) },
            onDelete = onDeleteGroup, onDismiss = { showGroups = false },
        )
    }
}

@Composable
internal fun DialogTitle(text: String) {
    Text(text, color = FlickColors.Ink, fontFamily = FlickType.Display, fontSize = 30.sp, lineHeight = 34.sp)
}
