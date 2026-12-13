package app.flickflicks.ui.lobby

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.flickflicks.R
import app.flickflicks.ui.theme.FlickColors

internal data class FilterChoice(val key: String, val label: String)

@Composable
internal fun FilterPicker(
    title: String,
    value: String,
    options: List<FilterChoice>,
    selectedKeys: Set<String>,
    onChoose: (String?) -> Unit,
    clearLabel: String? = null,
    multiple: Boolean = false,
    enabled: Boolean = true,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(FlickColors.LobbyCard)
            .clickable(enabled = enabled, role = Role.Button) { open = true }
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(title, color = FlickColors.LobbyMuted, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
        Text(value, color = FlickColors.Red)
    }
    if (!open) return
    var search by rememberSaveable { mutableStateOf("") }
    val matches = remember(options, search) {
        val term = search.trim()
        options.filter { it.label.contains(term, ignoreCase = true) || it.key.equals(term, ignoreCase = true) }
    }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { DialogTitle(title) },
        containerColor = FlickColors.Cream,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search, onValueChange = { search = it }, singleLine = true,
                    label = { Text(stringResource(R.string.filter_search)) }, modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 300.dp)) {
                    if (clearLabel != null && search.isBlank()) item {
                        FilterChoiceRow(clearLabel, selectedKeys.isEmpty(), multiple, true) {
                            onChoose(null)
                            open = false
                        }
                    }
                    items(matches, key = FilterChoice::key) { item ->
                        val isSelected = item.key in selectedKeys
                        FilterChoiceRow(item.label, isSelected, multiple, !multiple || isSelected || selectedKeys.size < 20) {
                            onChoose(item.key)
                            if (!multiple) open = false
                        }
                    }
                    if (matches.isEmpty()) item { LobbyBody(stringResource(R.string.filter_no_results), centered = false) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.lobby_done)) } },
    )
}

@Composable
private fun FilterChoiceRow(label: String, chosen: Boolean, multiple: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(enabled = enabled, role = if (multiple) Role.Checkbox else Role.RadioButton, onClick = onClick)
            .semantics { selected = chosen }.padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (multiple) Checkbox(checked = chosen, onCheckedChange = null, enabled = enabled)
        else RadioButton(selected = chosen, onClick = null)
        Text(label, color = if (enabled) FlickColors.Ink else FlickColors.Muted)
    }
}
