package app.flickflicks.ui.screens

import android.util.Patterns
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.flickflicks.R
import app.flickflicks.data.Usernames
import app.flickflicks.ui.AppViewModel
import app.flickflicks.ui.Screen
import app.flickflicks.ui.components.AuthField
import app.flickflicks.ui.components.BackArrow
import app.flickflicks.ui.components.GradientText
import app.flickflicks.ui.components.PillButton
import app.flickflicks.ui.components.PillStyle
import app.flickflicks.ui.components.SystemBarIcons
import app.flickflicks.ui.theme.Flick
import app.flickflicks.ui.theme.FlickType

/** Height of the Figma frame (iPhone 14/15 Pro): positions are scaled from it to the real screen. */
private const val FRAME_HEIGHT = 852f

/** Logo tile of the welcome page: grey rounded square (radius 42) holding the film-strip "F". */
@Composable
fun LogoTile(size: Dp = 194.dp) {
    Box(Modifier.size(size, size * 186f / 194f).background(Flick.SettingsGrey, RoundedCornerShape(size * 42f / 194f)),
        contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.logo_film), contentDescription = "Flick-Flicks logo",
            Modifier.size(size * 130f / 194f))
    }
}

@Composable
fun WelcomeScreen(vm: AppViewModel) {
    SystemBarIcons(dark = false)
    BoxWithConstraints(Modifier.fillMaxSize().background(Flick.WelcomeGradient)) {
        val h = maxHeight
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(h * (114f / FRAME_HEIGHT) - 24.dp))
            LogoTile()
            Spacer(Modifier.height(18.dp))
            Text("FLICK-FLICKS", style = FlickType.Brand, color = Color.White)
            Spacer(Modifier.height(h * (36f / FRAME_HEIGHT)))
            PillButton("Sign in", { vm.navigate(Screen.SignIn) }, Modifier.widthIn(max = 246.dp).fillMaxWidth(),
                style = PillStyle.WhiteOutline, height = 41.dp)
            Spacer(Modifier.height(41.dp))
            PillButton("Sign up", { vm.navigate(Screen.SignUp) }, Modifier.widthIn(max = 246.dp).fillMaxWidth(),
                style = PillStyle.White, height = 40.dp)
            Spacer(Modifier.height(32.dp))
        }
    }
}

/** Gradient header with the back arrow, then the white sheet (radius 39) that holds the form. */
@Composable
private fun AuthSheet(sheetTop: Float, onBack: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    SystemBarIcons(dark = false)
    BoxWithConstraints(Modifier.fillMaxSize().background(Flick.HeaderGradient)) {
        val h = maxHeight
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(h * (sheetTop / FRAME_HEIGHT)).statusBarsPadding()) {
                if (onBack != null) BackArrow(onBack, Color.White, Modifier.padding(start = 6.dp, top = 24.dp))
            }
            Column(
                Modifier.fillMaxWidth().heightIn(min = h * ((FRAME_HEIGHT - sheetTop) / FRAME_HEIGHT))
                    .background(Color.White, RoundedCornerShape(topStart = 39.dp, topEnd = 39.dp))
                    .navigationBarsPadding().padding(horizontal = 60.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content,
            )
        }
    }
}

private val fieldWidth = Modifier.widthIn(max = 320.dp).fillMaxWidth()

@Composable
fun SignInScreen(vm: AppViewModel) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    val valid = Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() && password.isNotEmpty()
    AuthSheet(297f, onBack = { vm.back() }) {
        Spacer(Modifier.height(56.dp))
        GradientText("Welcome back!", FlickType.AuthTitle, textAlign = TextAlign.Center)
        Spacer(Modifier.height(56.dp))
        AuthField(email, { email = it }, "Email", fieldWidth, keyboardType = KeyboardType.Email)
        Spacer(Modifier.height(32.dp))
        AuthField(password, { password = it }, "Password", fieldWidth, password = true, imeAction = ImeAction.Done,
            onDone = { if (valid) vm.signIn(email, password) })
        Box(fieldWidth.padding(top = 18.dp), contentAlignment = Alignment.CenterEnd) {
            Text("forgot password ?", style = FlickType.BrawlerSmall, color = Color.Black,
                modifier = Modifier.clickable(role = Role.Button) {
                    if (Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) vm.resetPassword(email.trim())
                    else vm.message = "Type your email first, then tap \"forgot password\"."
                }.padding(vertical = 6.dp))
        }
        Spacer(Modifier.height(54.dp))
        PillButton("Sign in", { vm.signIn(email, password) }, Modifier.widthIn(max = 246.dp).fillMaxWidth(),
            style = PillStyle.Gradient, enabled = valid, loading = vm.busy, height = 40.dp)
        Spacer(Modifier.height(48.dp))
    }
}

@Composable
fun SignUpScreen(vm: AppViewModel) {
    var username by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    val problem = when {
        username.isNotEmpty() && !Usernames.isValid(username.trim()) -> "Username: 3 to 24 letters, digits or underscores."
        email.isNotEmpty() && !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() -> "Enter a valid email address."
        password.isNotEmpty() && password.length < 6 -> "Password: at least 6 characters."
        confirm.isNotEmpty() && confirm != password -> "The passwords do not match."
        else -> null
    }
    val valid = problem == null && username.isNotBlank() && email.isNotBlank() && password.isNotEmpty() && confirm == password
    AuthSheet(180f, onBack = { vm.back() }) {
        Spacer(Modifier.height(57.dp))
        Box(fieldWidth) { GradientText("Create your account", FlickType.AuthTitle) }
        Spacer(Modifier.height(69.dp))
        Column(verticalArrangement = Arrangement.spacedBy(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AuthField(username, { username = it }, "Username", fieldWidth)
            AuthField(email, { email = it }, "Email", fieldWidth, keyboardType = KeyboardType.Email)
            AuthField(password, { password = it }, "Password", fieldWidth, password = true)
            AuthField(confirm, { confirm = it }, "Confirm Password", fieldWidth, password = true, imeAction = ImeAction.Done,
                onDone = { if (valid) vm.signUp(username.trim(), email.trim(), password) })
        }
        Box(Modifier.height(83.dp).then(fieldWidth), contentAlignment = Alignment.Center) {
            if (problem != null) Text(problem, style = FlickType.BrawlerSmall, color = Flick.Crimson, textAlign = TextAlign.Center)
        }
        PillButton("Sign up", { vm.signUp(username.trim(), email.trim(), password) }, Modifier.widthIn(max = 246.dp).fillMaxWidth(),
            style = PillStyle.Gradient, enabled = valid, loading = vm.busy, height = 40.dp)
        Spacer(Modifier.height(48.dp))
    }
}

/** Shown when the account has no username yet (sign-up interrupted, or an older account). */
@Composable
fun UsernameScreen(vm: AppViewModel) {
    var username by rememberSaveable { mutableStateOf(vm.pendingUsername.orEmpty()) }
    val valid = Usernames.isValid(username.trim())
    AuthSheet(180f, onBack = null) {
        Spacer(Modifier.height(57.dp))
        Box(fieldWidth) { GradientText("Choose a username", FlickType.AuthTitle) }
        Spacer(Modifier.height(16.dp))
        Text("Your friends will find you with it. It cannot be changed later.", fieldWidth,
            style = FlickType.BrawlerSmall, color = Flick.PlaceholderGrey)
        Spacer(Modifier.height(48.dp))
        AuthField(username, { username = it }, "Username", fieldWidth, imeAction = ImeAction.Done,
            onDone = { if (valid) vm.chooseUsername(username.trim()) })
        Box(Modifier.height(64.dp).then(fieldWidth), contentAlignment = Alignment.Center) {
            if (username.isNotEmpty() && !valid)
                Text("3 to 24 letters, digits or underscores, with at least one letter.", style = FlickType.BrawlerSmall,
                    color = Flick.Crimson, textAlign = TextAlign.Center)
        }
        PillButton("Continue", { vm.chooseUsername(username.trim()) }, Modifier.widthIn(max = 246.dp).fillMaxWidth(),
            style = PillStyle.Gradient, enabled = valid, loading = vm.busy, height = 40.dp)
        Spacer(Modifier.height(24.dp))
        Text("Sign out", style = FlickType.BrawlerSmall, color = Color.Black,
            modifier = Modifier.clickable(role = Role.Button) { vm.signOut() }.padding(8.dp))
        Spacer(Modifier.height(48.dp))
    }
}

/** Welcome gradient with the logo, while the profile loads. */
@Composable
fun SplashScreen() {
    SystemBarIcons(dark = false)
    Box(Modifier.fillMaxSize().background(Flick.WelcomeGradient), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LogoTile(140.dp)
            Spacer(Modifier.height(32.dp))
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        }
    }
}
