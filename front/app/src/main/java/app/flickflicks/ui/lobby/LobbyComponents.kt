package app.flickflicks.ui.lobby

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flickflicks.ui.components.FilmBackButton
import app.flickflicks.ui.theme.FlickColors
import app.flickflicks.ui.theme.FlickTitleGradient
import app.flickflicks.ui.theme.FlickType
import java.util.Locale

internal val LobbyWidth = 321.dp

@Composable
internal fun LobbyPage(
    onBack: (() -> Unit)? = null,
    centered: Boolean = true,
    bottomPadding: Dp = 32.dp,
    topContent: @Composable BoxScope.() -> Unit = {},
    content: @Composable ColumnScope.(Boolean) -> Unit,
) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(FlickColors.Cream)
            .safeDrawingPadding()
            .imePadding(),
    ) {
        val viewportHeight = maxHeight
        val compact = viewportHeight < 690.dp
        val contentBottom = if (centered && !compact) 108.dp else bottomPadding
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 393.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = viewportHeight)
                .padding(start = 24.dp, end = 24.dp, top = 56.dp, bottom = contentBottom),
            verticalArrangement = if (centered) Arrangement.Center else Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            content(compact)
        }
        if (onBack != null) {
            FilmBackButton(onBack, Modifier.align(Alignment.TopStart).padding(start = 8.dp))
        }
        topContent()
    }
}

@Composable
internal fun LobbyHeadline(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 56.sp,
    gradient: Boolean = false,
) {
    val style = if (gradient) TextStyle(brush = FlickTitleGradient) else TextStyle(color = FlickColors.Red)
    Text(
        text = text.uppercase(Locale.ROOT),
        modifier = modifier.semantics { heading() },
        style = style.copy(fontFamily = FlickType.Display, fontSize = size, lineHeight = size * 1.06f),
        textAlign = TextAlign.Center,
    )
}

@Composable
internal fun LobbyBody(
    text: String,
    modifier: Modifier = Modifier,
    centered: Boolean = true,
) {
    Text(
        text = text,
        modifier = modifier,
        color = FlickColors.LobbyMuted,
        fontFamily = FlickType.Body,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
    )
}

@Composable
internal fun LobbySubheading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = FlickColors.Ink,
        fontFamily = FlickType.Body,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
    )
}

@Composable
internal fun LobbyError(error: String?, modifier: Modifier = Modifier) {
    if (error.isNullOrBlank()) return
    Text(
        text = error,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = FlickColors.Red,
        fontFamily = FlickType.Body,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    )
}

@Composable
internal fun LobbyField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    cornerRadius: Dp = 16.dp,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val style = TextStyle(color = FlickColors.Ink, fontFamily = FlickType.Body, fontSize = 15.sp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .heightIn(min = 44.dp)
            .background(FlickColors.White, shape)
            .border(2.dp, FlickColors.FieldRed, shape)
            .semantics { contentDescription = label },
        enabled = enabled,
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(FlickColors.Red),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
    ) { input ->
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(label, modifier = Modifier.clearAndSetSemantics {}, style = style.copy(color = FlickColors.Muted))
            }
            input()
        }
    }
}

internal enum class LobbyIcon { Search, Lobbies }

@Composable
internal fun LobbyIconButton(icon: LobbyIcon, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.semantics { contentDescription = label }) {
        Canvas(Modifier.size(20.dp)) {
            val ink = FlickColors.Ink
            val stroke = 1.6.dp.toPx()
            when (icon) {
                LobbyIcon.Search -> {
                    val center = Offset(size.width * .43f, size.height * .43f)
                    drawCircle(ink, radius = size.width * .26f, center = center, style = Stroke(stroke))
                    drawLine(ink, Offset(size.width * .62f, size.height * .62f), Offset(size.width * .85f, size.height * .85f), stroke, StrokeCap.Round)
                }
                LobbyIcon.Lobbies -> {
                    for (row in 1..3) {
                        val y = size.height * row / 4
                        drawCircle(ink, radius = stroke / 2, center = Offset(size.width * .14f, y))
                        drawLine(ink, Offset(size.width * .34f, y), Offset(size.width * .88f, y), stroke, StrokeCap.Round)
                    }
                }
            }
        }
    }
}
