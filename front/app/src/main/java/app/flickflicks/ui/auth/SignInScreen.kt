package app.flickflicks.ui.auth

import android.util.Patterns
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flickflicks.R
import app.flickflicks.ui.components.AccountField
import app.flickflicks.ui.theme.FlickColors
import app.flickflicks.ui.theme.FlickType

@Composable
fun SignInScreen(
    onBack: () -> Unit,
    onSignIn: (String, String) -> Unit,
    onResetPassword: (String) -> Unit,
    busy: Boolean = false,
    error: String? = null,
    message: String? = null,
) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var resetOpen by rememberSaveable { mutableStateOf(false) }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    val missingCredentials = stringResource(R.string.auth_missing_credentials)

    fun submit() {
        if (busy) return
        validationError = if (username.isBlank() || password.isEmpty()) {
            missingCredentials
        } else {
            null
        }
        if (validationError == null) {
            focusManager.clearFocus()
            onSignIn(username.trim(), password)
        }
    }

    AuthForm(
        title = stringResource(R.string.auth_welcome_back),
        action = stringResource(R.string.auth_sign_in),
        panelStart = 0.35f,
        busy = busy,
        error = validationError ?: error,
        message = message,
        onBack = onBack,
        onSubmit = ::submit,
    ) {
        AccountField(
            label = stringResource(R.string.auth_login),
            value = username,
            onValueChange = {
                username = it
                validationError = null
            },
            type = ContentType.Username + ContentType.EmailAddress,
            keyboardType = KeyboardType.Email,
            enabled = !busy,
        )
        Spacer(Modifier.height(23.dp))
        AccountField(
            label = stringResource(R.string.auth_password),
            value = password,
            onValueChange = {
                password = it
                validationError = null
            },
            type = ContentType.Password,
            keyboardType = KeyboardType.Password,
            password = true,
            enabled = !busy,
            onDone = ::submit,
        )
        TextButton(
            onClick = {
                resetOpen = true
                validationError = null
            },
            enabled = !busy,
            modifier = Modifier.align(Alignment.End),
        ) {
            Text(
                text = stringResource(R.string.auth_forgot_password),
                color = FlickColors.Ink,
                fontFamily = FlickType.Serif,
                fontSize = 12.sp,
            )
        }
    }

    if (resetOpen) {
        ResetPasswordDialog(
            initialEmail = username.trim().takeIf { isValidEmail(it) }.orEmpty(),
            onDismiss = { resetOpen = false },
            onSend = { email ->
                resetOpen = false
                focusManager.clearFocus()
                onResetPassword(email)
            },
        )
    }
}

@Composable
private fun ResetPasswordDialog(initialEmail: String, onDismiss: () -> Unit, onSend: (String) -> Unit) {
    var email by rememberSaveable { mutableStateOf(initialEmail) }
    var showError by rememberSaveable { mutableStateOf(false) }

    fun send() {
        showError = !isValidEmail(email.trim())
        if (!showError) onSend(email.trim())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.auth_reset_title)) },
        text = {
            Column {
                Text(stringResource(R.string.auth_reset_hint))
                Spacer(Modifier.height(16.dp))
                AccountField(
                    label = stringResource(R.string.auth_email),
                    value = email,
                    onValueChange = {
                        email = it
                        showError = false
                    },
                    type = ContentType.EmailAddress,
                    keyboardType = KeyboardType.Email,
                    onDone = ::send,
                )
                if (showError) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.auth_invalid_email), color = FlickColors.FieldRed)
                }
            }
        },
        confirmButton = { TextButton(onClick = ::send) { Text(stringResource(R.string.auth_reset_send)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.account_dialog_cancel)) } },
    )
}

internal fun isValidEmail(value: String): Boolean = Patterns.EMAIL_ADDRESS.matcher(value).matches()
