package app.flickflicks.ui.lobby

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flickflicks.R
import app.flickflicks.model.Connection
import app.flickflicks.model.MovieFilters
import app.flickflicks.ui.components.FilmButton
import app.flickflicks.ui.components.FilmButtonStyle
import app.flickflicks.ui.theme.FlickColors
import app.flickflicks.ui.theme.FlickType

@Composable
internal fun GroupCreationScreen(
    friends: List<Connection>,
    selectedFriends: List<String>,
    onSelectionChange: (List<String>) -> Unit,
    catalog: LobbyCatalog,
    busy: Boolean,
    error: String?,
    onBack: () -> Unit,
    onFindFriends: () -> Unit,
    onCreate: (String, MovieFilters, List<String>) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var filters by rememberMovieFilters()
    val mutualFriends = friends.filter(Connection::isFriend)

    LobbyPage(onBack = onBack, centered = false, bottomPadding = 50.dp) { compact ->
        LobbyHeadline(stringResource(R.string.lobby_create_group), size = 44.sp, gradient = true)
        Spacer(Modifier.height(if (compact) 36.dp else 72.dp))
        LobbyField(
            value = name,
            onValueChange = { if (it.length <= 80) name = it },
            label = stringResource(R.string.lobby_group_name),
            modifier = Modifier.width(222.dp),
            enabled = !busy,
        )
        Spacer(Modifier.height(24.dp))
        MovieFilterControls(filters, catalog, enabled = !busy) { filters = it }
        Spacer(Modifier.height(if (compact) 24.dp else 40.dp))
        FriendSectionHeader(onFindFriends, enabled = !busy)
        Spacer(Modifier.height(24.dp))
        if (mutualFriends.isEmpty()) {
            LobbyBody(stringResource(
                if (friends.any { it.following && !it.followsYou }) R.string.friends_pending_help
                else R.string.lobby_no_friends,
            ))
        }
        mutualFriends.chunked(2).forEachIndexed { index, pair ->
            if (index > 0) Spacer(Modifier.height(if (compact) 20.dp else 34.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { friend ->
                    FriendChip(
                        username = friend.username,
                        selected = friend.username in selectedFriends,
                        enabled = !busy,
                        onSelect = { checked ->
                            onSelectionChange(if (checked) selectedFriends + friend.username else selectedFriends - friend.username)
                        },
                    )
                }
                if (pair.size == 1) Spacer(Modifier.width(136.dp))
            }
        }
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(24.dp))
        LobbyError(error, Modifier.padding(bottom = 12.dp))
        FilmButton(
            text = stringResource(if (busy) R.string.lobby_creating else R.string.lobby_create_group),
            onClick = {
                onCreate(
                    name.trim(),
                    filters,
                    mutualFriends.map(Connection::username).filter(selectedFriends::contains),
                )
            },
            modifier = Modifier.fillMaxWidth(),
            style = FilmButtonStyle.Group,
            enabled = !busy && name.isNotBlank(),
            radius = 18.dp,
            cinema = true,
        )
    }
}

@Composable
internal fun FriendSectionHeader(onFindFriends: () -> Unit, enabled: Boolean = true) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LobbySubheading(stringResource(R.string.lobby_invite_friends))
        LobbyIconButton(LobbyIcon.Search, stringResource(R.string.lobby_friend_search), onFindFriends, enabled)
    }
    HorizontalDivider(color = FlickColors.Divider, thickness = 1.dp)
}

@Composable
private fun FriendChip(username: String, selected: Boolean, enabled: Boolean, onSelect: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val background by animateColorAsState(if (selected) FlickColors.Selected else FlickColors.White, label = "Friend selection")
    Row(
        Modifier.width(136.dp).heightIn(min = 48.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, if (selected) FlickColors.FieldRed else FlickColors.Divider, shape)
            .toggleable(value = selected, enabled = enabled, role = Role.Checkbox, onValueChange = onSelect)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FriendAvatar(username, selected)
        Text(
            username,
            color = FlickColors.Ink,
            fontFamily = FlickType.Body,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
