package app.flickflicks.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import app.flickflicks.ui.theme.FlickColors

@Composable
internal fun SceneEntrance(destination: Destination, content: @Composable () -> Unit) {
    val entry = remember(destination) { Animatable(0f) }
    LaunchedEffect(entry) {
        entry.animateTo(1f, tween(durationMillis = 210, easing = FastOutSlowInEasing))
    }
    val background = when (destination) {
        Destination.Welcome, Destination.SignIn, Destination.SignUp -> FlickColors.Burgundy
        Destination.Settings -> FlickColors.SettingsGray
        else -> FlickColors.Cream
    }
    Box(Modifier.fillMaxSize().background(background)) {
        // Animate the incoming screen only. A departed form must no longer accept clicks.
        Box(Modifier.fillMaxSize().graphicsLayer {
            alpha = entry.value
            translationY = 8.dp.toPx() * (1f - entry.value)
        }) { content() }
    }
}
