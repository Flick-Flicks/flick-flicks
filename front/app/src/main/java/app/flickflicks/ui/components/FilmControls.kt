package app.flickflicks.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flickflicks.R
import app.flickflicks.ui.theme.FlickColors
import app.flickflicks.ui.theme.FlickTitleGradient
import app.flickflicks.ui.theme.FlickType

enum class FilmButtonStyle { Solid, Outline, Gradient, White, WhiteOutline, Group }

@Composable
fun FilmButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: FilmButtonStyle = FilmButtonStyle.Solid,
    enabled: Boolean = true,
    height: Dp = 56.dp,
    radius: Dp = 28.dp,
    cinema: Boolean = false,
) {
    val shape = RoundedCornerShape(radius)
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val pressScale = animateFloatAsState(if (pressed) .975f else 1f, tween(110), label = "Film button press")
    val fill = when (style) {
        FilmButtonStyle.Solid -> Brush.horizontalGradient(listOf(FlickColors.Red, FlickColors.Red))
        FilmButtonStyle.Gradient -> FlickTitleGradient
        FilmButtonStyle.White -> Brush.horizontalGradient(listOf(FlickColors.Paper, FlickColors.Paper))
        FilmButtonStyle.Group -> Brush.horizontalGradient(listOf(FlickColors.GroupBurgundy, FlickColors.GroupBurgundy))
        else -> null
    }
    val border = when (style) {
        FilmButtonStyle.Outline -> FlickColors.Red
        FilmButtonStyle.WhiteOutline -> FlickColors.White
        else -> null
    }
    val foreground = when (style) {
        FilmButtonStyle.White -> FlickColors.Black
        FilmButtonStyle.Outline -> FlickColors.Red
        else -> FlickColors.White
    }
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = pressScale.value; scaleY = pressScale.value }
            .heightIn(min = height)
            .sizeIn(minWidth = 48.dp)
            .alpha(if (enabled) 1f else 0.55f)
            .clip(shape)
            .then(if (fill == null) Modifier else Modifier.background(fill))
            .then(if (border == null) Modifier else Modifier.border(if (style == FilmButtonStyle.WhiteOutline) 2.dp else 1.dp, border, shape))
            .clickable(
                interactionSource = interactions, indication = LocalIndication.current,
                enabled = enabled, role = Role.Button, onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = foreground,
            fontFamily = if (cinema) FlickType.Display else FlickType.Body,
            fontSize = if (cinema) 22.sp else 16.sp,
            fontWeight = if (cinema) FontWeight.Normal else FontWeight.SemiBold,
        )
    }
}

@Composable
fun FilmBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = FlickColors.Ink,
) {
    val label = stringResource(R.string.back)
    IconButton(onClick = onClick, modifier = modifier.semantics { contentDescription = label }) {
        Canvas(Modifier.size(23.dp, 15.dp)) {
            val middle = size.height / 2
            val start = Offset(size.width * .12f, middle)
            val stroke = 2.dp.toPx()
            drawLine(color, start, Offset(size.width * .87f, middle), stroke, StrokeCap.Round)
            drawLine(color, start, Offset(size.width * .31f, size.height * .23f), stroke, StrokeCap.Round)
            drawLine(color, start, Offset(size.width * .31f, size.height * .77f), stroke, StrokeCap.Round)
        }
    }
}
