package app.flickflicks.ui.lobby

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flickflicks.R
import app.flickflicks.model.Connection
import app.flickflicks.model.Group
import app.flickflicks.ui.theme.FlickColors
import app.flickflicks.ui.theme.FlickType
import java.util.Locale

@Composable
internal fun PlayerGrid(group: Group, uid: String, username: String, connections: List<Connection>) {
    val known = connections.associateBy(Connection::uid)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        group.members.withIndex().chunked(2).forEach { members ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((index, member) in members) {
                    val label = if (member == uid) stringResource(R.string.friends_you, username)
                    else known[member]?.username ?: stringResource(R.string.friends_guest, index + 1)
                    PersonRow(label, Modifier.weight(1f)) {
                        if (group.ownerUid == member) {
                            Text(stringResource(R.string.friends_host), color = FlickColors.Red, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PersonRow(
    name: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
    note: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FriendAvatar(name)
        Column(Modifier.weight(1f)) {
            Text(name, color = FlickColors.Ink, fontFamily = FlickType.Body, fontSize = 14.sp,
                fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            note()
        }
        trailing()
    }
}

@Composable
internal fun ConnectionDirectory(connections: List<Connection>, busy: Boolean, onSetFollow: (String, Boolean) -> Unit, onChooseFriend: ((String) -> Unit)?, onRespond: (String, Boolean) -> Unit) {
    val sections = listOf(
        R.string.friends_requests to connections.filter { it.followsYou && !it.following },
        R.string.friends_mutual to connections.filter { it.isFriend },
        R.string.friends_following to connections.filter { it.following && !it.followsYou },
    )
    for ((title, people) in sections) {
        if (people.isEmpty()) continue
        LobbySubheading(stringResource(title))
        for (person in people) {
            if (person.followsYou && !person.following) {
                FriendRequestRow(person.username, busy, onRespond)
                continue
            }
            PersonRow(person.username, note = {
                if (person.isFriend && onChooseFriend != null) {
                    TextButton({ onChooseFriend(person.username) }, enabled = !busy) {
                        Text(stringResource(R.string.friends_invite_lobby))
                    }
                }
            }, trailing = {
                TextButton(onClick = { onSetFollow(person.username, !person.following) }, enabled = !busy) {
                    Text(stringResource(if (person.following) R.string.lobby_friend_unfollow else R.string.friends_follow_back))
                }
            })
        }
    }
}

@Composable
internal fun FriendRequestRow(username: String, busy: Boolean, respond: (String, Boolean) -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    PersonRow(
        name = username,
        modifier = Modifier.background(FlickColors.Paper, shape)
            .border(1.dp, FlickColors.Divider, shape)
            .padding(start = 12.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FriendAction(
                    R.drawable.ic_vote_pass, stringResource(R.string.friend_decline_named, username),
                    Color(0xFFF8ECE8), FlickColors.Burgundy, !busy,
                ) { respond(username, false) }
                FriendAction(
                    R.drawable.ic_vote_like, stringResource(R.string.friend_accept_named, username),
                    Color(0xFF245746), FlickColors.White, !busy,
                ) { respond(username, true) }
            }
        },
    )
}

@Composable
private fun FriendAction(icon: Int, label: String, fill: Color, tint: Color, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) {
        Box(
            Modifier.size(40.dp).background(if (enabled) fill else FlickColors.Divider, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription = label, modifier = Modifier.size(20.dp),
                tint = if (enabled) tint else FlickColors.Muted)
        }
    }
}

private val FriendAvatarPalette = listOf(
    Color(0xFFE8E2EE) to Color(0xFF655574),
    Color(0xFFF4E1D8) to Color(0xFF9A5037),
    Color(0xFFDCE8DF) to Color(0xFF42634C),
    Color(0xFFE7E2F1) to Color(0xFF6A5685),
    Color(0xFFE5EBD7) to Color(0xFF5C6A39),
    Color(0xFFE4E6EC) to Color(0xFF536079),
)

@Composable
internal fun FriendAvatar(username: String, selected: Boolean = false) {
    val (background, foreground) = FriendAvatarPalette[Math.floorMod(username.hashCode(), FriendAvatarPalette.size)]
    Box(
        Modifier.size(30.dp).background(background, CircleShape).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Canvas(Modifier.size(14.dp)) {
                val corner = Offset(size.width * .40f, size.height * .73f)
                val stroke = 1.6.dp.toPx()
                drawLine(foreground, Offset(size.width * .13f, size.height * .49f), corner, stroke, StrokeCap.Round)
                drawLine(foreground, corner, Offset(size.width * .88f, size.height * .24f), stroke, StrokeCap.Round)
            }
        } else {
            Text(
                username.take(1).uppercase(Locale.ROOT),
                color = foreground,
                fontFamily = FlickType.Body,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
            )
        }
    }
}
