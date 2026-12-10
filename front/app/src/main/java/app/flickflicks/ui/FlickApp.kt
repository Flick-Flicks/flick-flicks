package app.flickflicks.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import app.flickflicks.data.ProfileState
import app.flickflicks.ui.components.MessageBanner
import app.flickflicks.ui.screens.CreateNightScreen
import app.flickflicks.ui.screens.FriendsScreen
import app.flickflicks.ui.screens.InvitationsScreen
import app.flickflicks.ui.screens.LandingScreen
import app.flickflicks.ui.screens.NightScreen
import app.flickflicks.ui.screens.SettingsScreen
import app.flickflicks.ui.screens.SignInScreen
import app.flickflicks.ui.screens.SignUpScreen
import app.flickflicks.ui.screens.SplashScreen
import app.flickflicks.ui.screens.UsernameScreen
import app.flickflicks.ui.screens.WelcomeScreen
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect

@Composable
fun FlickApp(vm: AppViewModel) {
    val uid by vm.uid.collectAsState()
    val profile by vm.profile.collectAsState()
    BackHandler(vm.backstack.size > 1) { vm.back() }
    LaunchedEffect(vm.message) {
        if (vm.message != null) { delay(4500); vm.message = null }
    }
    Box(Modifier.fillMaxSize()) {
        val target: Any = when {
            uid == null -> vm.screen
            profile == ProfileState.Loading -> "splash"
            profile == ProfileState.Missing -> "username"
            else -> vm.screen
        }
        AnimatedContent(target, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "screen") { screen ->
            when (screen) {
                "splash" -> SplashScreen()
                "username" -> UsernameScreen(vm)
                Screen.Welcome -> WelcomeScreen(vm)
                Screen.SignIn -> SignInScreen(vm)
                Screen.SignUp -> SignUpScreen(vm)
                Screen.Landing -> LandingScreen(vm)
                Screen.CreateNight -> CreateNightScreen(vm)
                Screen.Friends -> FriendsScreen(vm)
                Screen.Settings -> SettingsScreen(vm)
                is Screen.Invitations -> InvitationsScreen(vm, screen.focusId)
                is Screen.Night -> NightScreen(vm, screen.id)
                else -> SplashScreen()
            }
        }
        MessageBanner(vm.message) { vm.message = null }
    }
}
