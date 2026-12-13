package app.flickflicks.ui.lobby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.flickflicks.R
import app.flickflicks.model.Connection
import app.flickflicks.ui.components.FilmButton
import app.flickflicks.ui.components.FilmButtonStyle
import app.flickflicks.ui.theme.FlickColors

@Composable
fun FriendsDialog(
    result: Connection?,
    connections: List<Connection>,
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSearch: (String) -> Unit,
    onSetFollow: (String, Boolean) -> Unit,
    onRespond: (String, Boolean) -> Unit,
    onChooseFriend: ((String) -> Unit)?,
) {
    var query by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { DialogTitle(stringResource(R.string.lobby_friend_search)) },
        text = {
            val focusManager = LocalFocusManager.current
            val search = {
                if (!busy && query.isNotBlank()) {
                    focusManager.clearFocus()
                    onSearch(query.trim())
                }
            }
            Column(
                Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (connections.isEmpty()) LobbyBody(stringResource(R.string.lobby_friend_search_help), centered = false)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LobbyField(
                        value = query,
                        onValueChange = { query = it },
                        label = stringResource(R.string.lobby_friend_username),
                        modifier = Modifier.weight(1f),
                        enabled = !busy,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { search() }),
                    )
                    TextButton(onClick = search, enabled = !busy && query.isNotBlank()) {
                        Text(stringResource(R.string.lobby_search))
                    }
                }
                if (result != null && result.username.equals(query.trim(), ignoreCase = true)) {
                    val current = connections.firstOrNull { it.username == result.username } ?: result
                    SearchResult(current, busy, onSetFollow, onRespond)
                    if (current.isFriend && onChooseFriend != null) {
                        TextButton({ onChooseFriend(current.username) }, enabled = !busy) {
                            Text(stringResource(R.string.friends_invite_lobby))
                        }
                    }
                }
                LobbyError(error)
                if (query.isBlank()) ConnectionDirectory(connections, busy, onSetFollow, onChooseFriend, onRespond)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.lobby_done)) }
        },
        containerColor = FlickColors.Cream,
    )
}

@Composable
private fun SearchResult(user: Connection, busy: Boolean, onSetFollow: (String, Boolean) -> Unit, onRespond: (String, Boolean) -> Unit) {
    if (user.followsYou && !user.following && !user.isSelf) {
        FriendRequestRow(user.username, busy, onRespond)
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FriendAvatar(user.username)
        LobbySubheading(user.username)
    }
    val status = when {
        user.isSelf -> R.string.lobby_friend_self
        user.isFriend -> R.string.lobby_friend_mutual
        user.followsYou -> R.string.lobby_friend_follows_you
        user.following -> R.string.lobby_friend_following
        else -> null
    }
    if (status != null) LobbyBody(stringResource(status), centered = false)
    if (!user.isSelf) {
        FilmButton(
            text = stringResource(when {
                user.following -> R.string.lobby_friend_unfollow
                user.followsYou -> R.string.friends_follow_back
                else -> R.string.lobby_friend_follow
            }),
            onClick = { onSetFollow(user.username, !user.following) },
            modifier = Modifier.fillMaxWidth(),
            style = FilmButtonStyle.Outline,
            enabled = !busy,
        )
    }
}
