package app.flickflicks.ui.auth

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flickflicks.R
import app.flickflicks.ui.components.FilmButton
import app.flickflicks.ui.components.FilmButtonStyle
import app.flickflicks.ui.theme.FlickColors
import app.flickflicks.ui.theme.FlickGradient
import app.flickflicks.ui.theme.FlickType

@Composable
fun WelcomeScreen(onSignIn: () -> Unit, onSignUp: () -> Unit) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(FlickGradient).safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val topSpace = (maxHeight * 0.11f).coerceIn(24.dp, 96.dp)
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 24.dp, top = topSpace, end = 24.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FilmMark()
            Spacer(Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.auth_wordmark),
                color = FlickColors.White,
                fontFamily = FlickType.Display,
                fontSize = 32.sp,
                lineHeight = 38.sp,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(48.dp))
            FilmButton(
                text = stringResource(R.string.auth_sign_in),
                onClick = onSignIn,
                modifier = Modifier.widthIn(max = 246.dp).fillMaxWidth(),
                style = FilmButtonStyle.WhiteOutline,
                height = 40.dp,
                cinema = true,
            )
            Spacer(Modifier.height(33.dp))
            FilmButton(
                text = stringResource(R.string.auth_sign_up),
                onClick = onSignUp,
                modifier = Modifier.widthIn(max = 246.dp).fillMaxWidth(),
                style = FilmButtonStyle.White,
                height = 40.dp,
                cinema = true,
            )
        }
    }
}

@Composable
private fun FilmMark() {
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(reveal) {
        reveal.animateTo(1f, tween(durationMillis = 540, easing = FastOutSlowInEasing))
    }
    Canvas(
        Modifier.size(width = 194.dp, height = 186.dp)
            .background(FlickColors.SettingsGray, RoundedCornerShape(42.dp)),
    ) {
        withTransform({ scale(size.width / 194f, size.height / 186f, pivot = Offset.Zero) }) {
            for ((row, width) in listOf(128f, 86f, 43f).withIndex()) {
                val top = 32f + row * 46f
                val fraction = ((reveal.value - row * .14f) / .72f).coerceIn(0f, 1f)
                clipRect(left = 31f, top = top, right = 31f + width * fraction, bottom = top + 36f) {
                    filmStrip(left = 31f, top = top, width = width)
                }
            }
        }
    }
}

private fun DrawScope.filmStrip(left: Float, top: Float, width: Float) {
    drawRect(FlickColors.Black, Offset(left, top), Size(width, 36f))
    val holes = (width / 5f).toInt()
    val margin = (width - (holes - 1) * 5f - 2.5f) / 2f
    repeat(holes) { index ->
        val x = left + margin + 5f * index
        drawRect(FlickColors.SettingsGray, Offset(x, top + 2.5f), Size(2.5f, 3.5f))
        drawRect(FlickColors.SettingsGray, Offset(x, top + 30f), Size(2.5f, 3.5f))
    }
}
