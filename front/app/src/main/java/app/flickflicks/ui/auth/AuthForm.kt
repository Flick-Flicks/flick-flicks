package app.flickflicks.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flickflicks.R
import app.flickflicks.ui.components.FilmBackButton
import app.flickflicks.ui.components.FilmButton
import app.flickflicks.ui.components.FilmButtonStyle
import app.flickflicks.ui.theme.FlickColors
import app.flickflicks.ui.theme.FlickGradient
import app.flickflicks.ui.theme.FlickTitleGradient
import app.flickflicks.ui.theme.FlickType

@Composable
internal fun AuthForm(
    title: String,
    action: String,
    panelStart: Float,
    busy: Boolean,
    error: String?,
    message: String? = null,
    onBack: () -> Unit,
    onSubmit: () -> Unit,
    fields: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(
        Modifier.fillMaxSize().background(FlickGradient).displayCutoutPadding().imePadding(),
    ) {
        val compact = maxHeight < 540.dp
        val panelStartOffset = if (compact) 88.dp else (maxHeight * panelStart).coerceAtMost(300.dp)
        val panelShape = RoundedCornerShape(topStart = 39.dp, topEnd = 39.dp)
        Column(
            modifier = Modifier.align(Alignment.TopCenter).padding(top = panelStartOffset)
                .widthIn(max = 580.dp).fillMaxSize().clip(panelShape).background(FlickColors.White)
                .navigationBarsPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 30.dp, vertical = if (compact) 24.dp else 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = TextStyle(
                    brush = FlickTitleGradient,
                    fontFamily = FlickType.Display,
                    fontSize = 40.sp,
                    lineHeight = 46.sp,
                    textAlign = TextAlign.Center,
                ),
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(if (compact) 24.dp else 64.dp))
            Column(Modifier.widthIn(max = 271.dp).fillMaxWidth(), content = fields)
            val feedback = error ?: message
            if (feedback != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = feedback,
                    color = if (error != null) FlickColors.FieldRed else FlickColors.Ink,
                    fontFamily = FlickType.Body,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.widthIn(max = 271.dp).fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Spacer(Modifier.height(if (compact) 22.dp else 66.dp))
            FilmButton(
                text = if (busy) stringResource(R.string.auth_please_wait) else action,
                onClick = onSubmit,
                modifier = Modifier.widthIn(max = 246.dp).fillMaxWidth(),
                style = FilmButtonStyle.Gradient,
                enabled = !busy,
                height = 40.dp,
                cinema = true,
            )
        }
        FilmBackButton(
            onClick = onBack,
            modifier = Modifier.statusBarsPadding().padding(start = 16.dp, top = if (compact) 2.dp else 44.dp),
            color = FlickColors.White,
        )
    }
}
