package app.flickflicks.ui.lobby

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flickflicks.R
import app.flickflicks.model.Invitation
import app.flickflicks.ui.components.FilmButton
import app.flickflicks.ui.components.FilmButtonStyle
import app.flickflicks.ui.theme.FlickColors
import app.flickflicks.ui.theme.FlickType
import java.util.Locale

@Composable
fun InvitationScreen(
    invitation: Invitation,
    busy: Boolean,
    error: String?,
    onBack: () -> Unit,
    onJoin: () -> Unit,
    onDecline: () -> Unit,
) {
    LobbyPage(onBack = onBack) {
        Column(Modifier.widthIn(max = LobbyWidth).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            LobbyHeadline(stringResource(R.string.lobby_invitation_title))
            Spacer(Modifier.height(8.dp))
            LobbyBody(stringResource(R.string.lobby_invitation_sender, invitation.senderUsername))
            Spacer(Modifier.height(24.dp))
            LobbyNameCard(invitation.groupName)
            Spacer(Modifier.height(24.dp))
            FilmButton(stringResource(R.string.lobby_invitation_join), onJoin, Modifier.fillMaxWidth(), enabled = !busy)
            Spacer(Modifier.height(12.dp))
            FilmButton(stringResource(R.string.lobby_invitation_decline), onDecline, Modifier.fillMaxWidth(), FilmButtonStyle.Outline, enabled = !busy)
            LobbyError(error, Modifier.padding(top = 12.dp))
        }
    }
}

@Composable
fun InvitationInboxScreen(
    invitations: List<Invitation>,
    busy: Boolean,
    error: String?,
    onBack: () -> Unit,
    onFindFriends: () -> Unit,
    onDecline: (String) -> Unit,
    onOpenInvitation: (String) -> Unit,
) {
    LobbyPage(onBack = onBack) {
        Column(
            Modifier.widthIn(max = LobbyWidth).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LobbyHeadline(stringResource(R.string.lobby_invitation_inbox))
            if (invitations.isEmpty() && !busy && error == null) {
                LobbyBody(stringResource(R.string.lobby_invitation_none))
                TextButton(onClick = onFindFriends) { Text(stringResource(R.string.lobby_friend_search)) }
            }
            invitations.forEach { invitation ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, FlickColors.LobbyBorder),
                    colors = CardDefaults.cardColors(containerColor = FlickColors.LobbyCard),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)
                            .clickable(enabled = !busy, role = Role.Button) { onOpenInvitation(invitation.id) }
                            .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 14.dp)) {
                            LobbySubheading(invitation.groupName)
                            LobbyBody(stringResource(R.string.lobby_invitation_sender, invitation.senderUsername), centered = false)
                        }
                        val declineLabel = stringResource(R.string.invitation_decline_named, invitation.groupName)
                        TextButton(onClick = { onDecline(invitation.id) }, enabled = !busy,
                            modifier = Modifier.padding(end = 6.dp).semantics { contentDescription = declineLabel }) {
                            Text(stringResource(R.string.lobby_invitation_decline))
                        }
                    }
                }
            }
            LobbyError(error)
        }
    }
}

@Composable
internal fun LobbyNameCard(name: String) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth().heightIn(min = 81.dp).background(FlickColors.LobbyCard, shape)
            .border(1.dp, FlickColors.LobbyBorder, shape).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            stringResource(R.string.lobby_invitation_lobby).uppercase(Locale.ROOT),
            color = FlickColors.LobbyMuted,
            fontFamily = FlickType.Body,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 1.4.sp,
        )
        Text(
            name,
            modifier = Modifier.padding(top = 4.dp),
            color = FlickColors.LobbyInk,
            fontFamily = FlickType.Body,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = 24.sp,
            textAlign = TextAlign.Center,
        )
    }
}
