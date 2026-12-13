package app.flickflicks.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.flickflicks.R
import app.flickflicks.ui.components.AccountField

@Composable
internal fun DeleteAccountDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var password by remember { mutableStateOf("") }

    fun submit() {
        if (password.isNotEmpty()) onConfirm(password)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_delete_title)) },
        text = {
            Column {
                Text(stringResource(R.string.settings_delete_hint))
                Spacer(Modifier.height(16.dp))
                AccountField(
                    label = stringResource(R.string.auth_password),
                    value = password,
                    onValueChange = { password = it },
                    type = ContentType.Password,
                    keyboardType = KeyboardType.Password,
                    password = true,
                    onDone = ::submit,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = ::submit, enabled = password.isNotEmpty()) {
                Text(stringResource(R.string.settings_delete))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.account_dialog_cancel)) } },
    )
}

@Composable
internal fun EditProfileDialog(
    displayName: String?,
    username: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(displayName.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_edit_profile)) },
        text = {
            Column {
                Text(stringResource(R.string.settings_username, username), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.settings_display_name)) },
                    singleLine = true,
                    isError = name.trim().length > 40,
                    supportingText = if (name.trim().length > 40) {
                        { Text(stringResource(R.string.settings_long_display_name)) }
                    } else {
                        null
                    },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name.trim()) }, enabled = name.trim().length <= 40) {
                Text(stringResource(R.string.settings_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.account_dialog_cancel)) } },
    )
}
