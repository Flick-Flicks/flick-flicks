package app.flickflicks.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flickflicks.R
import app.flickflicks.ui.components.FilmBackButton
import app.flickflicks.ui.theme.FlickColors
import app.flickflicks.ui.theme.FlickType

@Composable
fun SettingsScreen(
    username: String,
    notificationsEnabled: Boolean,
    onBack: () -> Unit,
    onNotificationsChange: (Boolean) -> Unit,
    onFriends: () -> Unit,
    onContact: () -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: (String) -> Unit,
    busy: Boolean = false,
    error: String? = null,
    email: String? = null,
    displayName: String? = null,
    onEditDisplayName: ((String) -> Unit)? = null,
) {
    var confirmDeletion by rememberSaveable { mutableStateOf(false) }
    var editProfile by rememberSaveable { mutableStateOf(false) }
    var showCredits by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(FlickColors.SettingsGray).safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val compact = maxHeight < 630.dp
        Column(
            modifier = Modifier.widthIn(max = 452.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 10.dp, top = if (compact) 16.dp else 43.dp, end = 10.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                FilmBackButton(onClick = onBack, color = FlickColors.Black)
                Text(
                    text = stringResource(R.string.settings_title),
                    fontFamily = FlickType.Display,
                    fontSize = 32.sp,
                    color = FlickColors.Black,
                    modifier = Modifier.padding(start = 18.dp).semantics { heading() },
                )
            }
            Spacer(Modifier.height(if (compact) 36.dp else 95.dp))
            Column(
                modifier = Modifier.widthIn(max = 312.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                ProfileCard(
                    onFriends = onFriends,
                    username = username,
                    displayName = displayName,
                    email = email,
                    notificationsEnabled = notificationsEnabled,
                    onNotificationsChange = onNotificationsChange,
                    busy = busy,
                    onEdit = if (onEditDisplayName == null) null else { { editProfile = true } },
                )
                SettingsAction(stringResource(R.string.settings_contact), SettingsIcon.Contact, onContact, enabled = !busy)
                SettingsAction(stringResource(R.string.settings_logout), SettingsIcon.Logout, onLogout, enabled = !busy)
                SettingsAction(
                    label = stringResource(R.string.settings_delete),
                    icon = SettingsIcon.Delete,
                    onClick = { confirmDeletion = true },
                    enabled = !busy,
                )
                if (error != null) {
                    Text(
                        text = error,
                        color = FlickColors.Burgundy,
                        fontFamily = FlickType.Body,
                        fontSize = 13.sp,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                TextButton(onClick = { showCredits = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(stringResource(R.string.settings_credits))
                }
            }
        }
    }

    if (confirmDeletion) {
        DeleteAccountDialog(
            onDismiss = { confirmDeletion = false },
            onConfirm = { password ->
                confirmDeletion = false
                onDeleteAccount(password)
            },
        )
    }
    if (editProfile && onEditDisplayName != null) {
        EditProfileDialog(
            displayName = displayName,
            username = username,
            onDismiss = { editProfile = false },
            onSave = { name ->
                editProfile = false
                onEditDisplayName(name)
            },
        )
    }
    if (showCredits) AlertDialog(
        onDismissRequest = { showCredits = false },
        title = { Text(stringResource(R.string.settings_credits), fontFamily = FlickType.Display, fontSize = 30.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Image(painterResource(R.drawable.tmdb_logo), contentDescription = "TMDB", modifier = Modifier.width(108.dp))
                Text(stringResource(R.string.settings_tmdb_notice))
                Text(stringResource(R.string.settings_watch_credits))
            }
        },
        confirmButton = { TextButton(onClick = { showCredits = false }) { Text(stringResource(R.string.lobby_done)) } },
        containerColor = FlickColors.White,
    )
}
