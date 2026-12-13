package app.flickflicks.ui.auth

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.flickflicks.R
import app.flickflicks.ui.components.AccountField

private val usernamePattern = Regex("[A-Za-z0-9_]{3,24}")

@Composable
fun SignUpScreen(
    onBack: () -> Unit,
    onSignUp: (String, String, String) -> Unit,
    busy: Boolean = false,
    error: String? = null,
) {
    var username by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    val invalidUsername = stringResource(R.string.auth_invalid_username)
    val invalidEmail = stringResource(R.string.auth_invalid_email)
    val shortPassword = stringResource(R.string.auth_short_password)
    val passwordMismatch = stringResource(R.string.auth_password_mismatch)

    fun submit() {
        if (busy) return
        validationError = when {
            !isValidUsername(username.trim()) -> invalidUsername
            !isValidEmail(email.trim()) -> invalidEmail
            password.length < 6 -> shortPassword
            password != confirmation -> passwordMismatch
            else -> null
        }
        if (validationError == null) {
            focusManager.clearFocus()
            onSignUp(username.trim(), email.trim(), password)
        }
    }

    AuthForm(
        title = stringResource(R.string.auth_create_account),
        action = stringResource(R.string.auth_sign_up),
        panelStart = 0.21f,
        busy = busy,
        error = validationError ?: error,
        onBack = onBack,
        onSubmit = ::submit,
    ) {
        AccountField(
            label = stringResource(R.string.auth_username),
            value = username,
            onValueChange = {
                username = it
                validationError = null
            },
            type = ContentType.NewUsername,
            enabled = !busy,
        )
        Spacer(Modifier.height(19.dp))
        AccountField(
            label = stringResource(R.string.auth_email),
            value = email,
            onValueChange = {
                email = it
                validationError = null
            },
            type = ContentType.EmailAddress,
            keyboardType = KeyboardType.Email,
            enabled = !busy,
        )
        Spacer(Modifier.height(19.dp))
        AccountField(
            label = stringResource(R.string.auth_password),
            value = password,
            onValueChange = {
                password = it
                validationError = null
            },
            type = ContentType.NewPassword,
            keyboardType = KeyboardType.Password,
            password = true,
            enabled = !busy,
        )
        Spacer(Modifier.height(19.dp))
        AccountField(
            label = stringResource(R.string.auth_confirm_password),
            value = confirmation,
            onValueChange = {
                confirmation = it
                validationError = null
            },
            type = ContentType.NewPassword,
            keyboardType = KeyboardType.Password,
            password = true,
            enabled = !busy,
            onDone = ::submit,
        )
    }
}

@Composable
fun ProfileCompletionScreen(
    onBack: () -> Unit,
    onComplete: (String) -> Unit,
    busy: Boolean = false,
    error: String? = null,
) {
    var username by rememberSaveable { mutableStateOf("") }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    val invalidUsername = stringResource(R.string.auth_invalid_username)

    fun submit() {
        if (busy) return
        val value = username.trim()
        if (isValidUsername(value)) {
            focusManager.clearFocus()
            onComplete(value)
        } else {
            validationError = invalidUsername
        }
    }

    AuthForm(
        title = stringResource(R.string.auth_choose_username),
        action = stringResource(R.string.auth_continue),
        panelStart = 0.35f,
        busy = busy,
        error = validationError ?: error,
        onBack = onBack,
        onSubmit = ::submit,
    ) {
        AccountField(
            label = stringResource(R.string.auth_username),
            value = username,
            onValueChange = {
                username = it
                validationError = null
            },
            type = ContentType.NewUsername,
            enabled = !busy,
            onDone = ::submit,
        )
    }
}

private fun isValidUsername(value: String): Boolean = usernamePattern.matches(value) && value.any(Char::isLetter)
