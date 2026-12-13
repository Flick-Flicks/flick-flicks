package app.flickflicks.ui.lobby

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flickflicks.R
import app.flickflicks.model.Connection
import app.flickflicks.model.Group
import app.flickflicks.model.InvitationStatus
import app.flickflicks.model.MovieFilters
import app.flickflicks.ui.components.FilmButton
import app.flickflicks.ui.components.FilmButtonStyle
import app.flickflicks.ui.theme.FlickColors

private enum class LobbyEdit { Name, Category, Delete }

@Composable
internal fun WaitingLobbyScreen(
    group: Group,
    catalog: LobbyCatalog,
    uid: String,
    username: String,
    connections: List<Connection>,
    sent: Map<String, InvitationStatus>,
    busy: Boolean,
    error: String?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    refreshing: Boolean,
    delayed: Boolean,
    onStart: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onInvite: (String) -> Unit,
    onUpdateFilters: (MovieFilters) -> Unit,
    onFindFriends: () -> Unit,
    message: String? = null,
) {
    val isHost = group.ownerUid == uid
    val canStart = group.members.size >= 2
    var edit by rememberSaveable(group.id) { mutableStateOf<LobbyEdit?>(null) }
    LaunchedEffect(group.filters.region, edit) {
        if (edit != LobbyEdit.Category && group.filters.genres.isNotEmpty()) catalog.load(group.filters.region)
    }

    LobbyPage(onBack = onBack, centered = !isHost, topContent = {
        TextButton(
            onClick = onRefresh, enabled = !refreshing && !busy,
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 12.dp),
        ) {
            if (refreshing) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = FlickColors.Burgundy)
            } else {
                Text(stringResource(if (delayed) R.string.lobby_retry else R.string.lobby_refresh))
            }
        }
    }) {
        Column(
            Modifier.widthIn(max = LobbyWidth).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LobbyHeadline(stringResource(R.string.lobby_title), size = 44.sp)
            LobbyNameCard(group.name)
            AnimatedContent(
                targetState = group.members.size,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                transitionSpec = { (slideInVertically(tween(180)) { it / 2 } + fadeIn(tween(180))) togetherWith fadeOut(tween(90)) },
                label = "Lobby member count",
            ) { count -> LobbyBody(pluralStringResource(R.plurals.lobby_member_count, count, count)) }
            AnimatedVisibility(visible = delayed) {
                LobbyBody(
                    stringResource(R.string.lobby_sync_delayed),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            PlayerGrid(group, uid, username, connections)
            val genres = catalog.options?.genres.orEmpty().filter { it.id in group.filters.genres }
            if (genres.isNotEmpty()) LobbyBody(genres.joinToString(", ") { it.name })
            if (!isHost) LobbyBody(stringResource(R.string.lobby_waiting_hint))
            if (isHost) {
                if (!canStart && !delayed) LobbyBody(stringResource(R.string.lobby_waiting_host_hint))
                FilmButton(
                    stringResource(R.string.lobby_start_vote), onStart, Modifier.fillMaxWidth(),
                    enabled = canStart && !busy,
                )
                FilmButton(
                    stringResource(R.string.lobby_change_category), { edit = LobbyEdit.Category }, Modifier.fillMaxWidth(),
                    style = FilmButtonStyle.Outline, enabled = !busy,
                )
                TextButton(onClick = { edit = LobbyEdit.Name }, enabled = !busy) {
                    Text(stringResource(R.string.lobby_rename))
                }
                HostFriendList(connections.filter(Connection::isFriend), group.members, sent, busy, onInvite, onFindFriends)
                TextButton(onClick = { edit = LobbyEdit.Delete }, enabled = !busy) {
                    Text(stringResource(R.string.lobby_delete), color = FlickColors.Red)
                }
            }
            if (message != null) LobbyBody(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            LobbyError(error)
        }
    }

    val close = { edit = null }
    when (edit) {
        LobbyEdit.Name -> RenameDialog(group.name, close) {
            edit = null
            onRename(it)
        }
        LobbyEdit.Category -> MovieFilterDialog(group.filters, catalog, close) {
            edit = null
            onUpdateFilters(it)
        }
        LobbyEdit.Delete -> AlertDialog(
            onDismissRequest = close,
            title = { DialogTitle(stringResource(R.string.lobby_delete_confirmation)) },
            text = { LobbyBody(stringResource(R.string.lobby_delete_explanation), centered = false) },
            confirmButton = {
                TextButton(onClick = {
                    edit = null
                    onDelete()
                }) { Text(stringResource(R.string.lobby_delete), color = FlickColors.Red) }
            },
            dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.lobby_delete_keep)) } },
            containerColor = FlickColors.Cream,
        )
        null -> Unit
    }
}

@Composable
private fun HostFriendList(
    friends: List<Connection>,
    members: List<String>,
    sent: Map<String, InvitationStatus>,
    busy: Boolean,
    onInvite: (String) -> Unit,
    onFindFriends: () -> Unit,
) {
    FriendSectionHeader(onFindFriends, enabled = !busy)
    val candidates = friends.filterNot { it.uid in members }
    if (candidates.isEmpty()) {
        LobbyBody(stringResource(if (friends.isEmpty()) R.string.lobby_no_friends else R.string.friends_all_joined))
    }
    for (friend in candidates) {
        PersonRow(friend.username, trailing = {
            val label = when (sent[friend.uid]) {
                InvitationStatus.PENDING -> R.string.invite_pending
                InvitationStatus.DECLINED -> R.string.invite_declined
                InvitationStatus.EXPIRED -> R.string.invite_expired
                InvitationStatus.ACCEPTED -> R.string.invite_accepted
                null -> null
            }
            if (label != null) {
                Text(stringResource(label), color = FlickColors.Muted, fontSize = 14.sp)
            } else {
                TextButton(onClick = { onInvite(friend.username) }, enabled = !busy) {
                    Text(stringResource(R.string.lobby_invite))
                }
            }
        })
    }
}

@Composable
private fun RenameDialog(name: String, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    var edited by rememberSaveable(name) { mutableStateOf(name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle(stringResource(R.string.lobby_rename)) },
        text = { LobbyField(edited, { if (it.length <= 80) edited = it }, stringResource(R.string.lobby_group_name)) },
        confirmButton = {
            TextButton(onClick = { onRename(edited.trim()) }, enabled = edited.isNotBlank() && edited.trim() != name) {
                Text(stringResource(R.string.lobby_save_name))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.lobby_cancel)) } },
        containerColor = FlickColors.Cream,
    )
}
