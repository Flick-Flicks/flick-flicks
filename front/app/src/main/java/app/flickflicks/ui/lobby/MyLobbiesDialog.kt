package app.flickflicks.ui.lobby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.flickflicks.R
import app.flickflicks.model.Group
import app.flickflicks.ui.theme.FlickColors

@Composable
internal fun MyLobbiesDialog(
    groups: List<Group>,
    ownerUid: String,
    busy: Boolean,
    actionError: String?,
    onOpen: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var revealed by rememberSaveable { mutableStateOf<String?>(null) }
    var confirming by rememberSaveable { mutableStateOf<String?>(null) }
    var submitted by rememberSaveable(confirming) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { DialogTitle(stringResource(R.string.lobby_yours)) }
                if (groups.any { it.ownerUid == ownerUid }) {
                    TextButton(
                        onClick = { editing = !editing; revealed = null }, enabled = !busy,
                    ) { Text(stringResource(if (editing) R.string.lobby_finish_editing else R.string.lobby_edit_list)) }
                }
            }
        },
        text = {
            if (groups.isEmpty()) LobbyBody(stringResource(R.string.lobby_list_empty), centered = false)
            else LazyColumn(
                Modifier.heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(groups, key = Group::id) { group ->
                    LobbyListRow(
                        group = group, owned = group.ownerUid == ownerUid,
                        revealed = revealed == group.id || editing, editing = editing, enabled = !busy,
                        onReveal = { open -> revealed = if (open) group.id else null },
                        onOpen = { onOpen(group.id) },
                        onDelete = { confirming = group.id },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.lobby_done)) }
        },
        containerColor = FlickColors.Cream,
    )
    val target = groups.firstOrNull { it.id == confirming && it.ownerUid == ownerUid } ?: return
    AlertDialog(
        onDismissRequest = { if (!busy) confirming = null },
        title = { DialogTitle(stringResource(R.string.lobby_remove_title, target.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LobbyBody(stringResource(R.string.lobby_remove_explanation), centered = false)
                if (submitted) LobbyError(actionError)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { submitted = true; onDelete(target.id) },
                enabled = !busy,
            ) { Text(stringResource(if (busy && submitted) R.string.lobby_removing else R.string.lobby_remove),
                color = FlickColors.Red) }
        },
        dismissButton = {
            TextButton(onClick = { confirming = null }, enabled = !busy) {
                Text(stringResource(R.string.lobby_delete_keep))
            }
        },
        containerColor = FlickColors.Cream,
    )
}
