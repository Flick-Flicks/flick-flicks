package app.flickflicks.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.flickflicks.R

object FlickColors {
    val Burgundy = Color(0xFF792525)
    val Red = Color(0xFFA22B2B)
    val BrightRed = Color(0xFFDF4545)
    val FieldRed = Color(0xFFB13131)
    val GroupBurgundy = Color(0xFF852D3E)
    val Cream = Color(0xFFF7F3EE)
    val Ink = Color(0xFF302324)
    val Muted = Color(0xFF776B69)
    val Paper = Color(0xFFFFFEFE)
    val LobbyCard = Color(0xFFFFFAF6)
    val LobbyBorder = Color(0xFFDDCAC2)
    val LobbyMuted = Color(0xFF5D504B)
    val LobbyInk = Color(0xFF352621)
    val Divider = Color(0xFFE9DFD8)
    val Selected = Color(0xFFFBEFED)
    val SettingsGray = Color(0xFFD9D9D9)
    val White = Color.White
    val Black = Color.Black
    val SwipePink = Color(0xFFDC7373)
}

@OptIn(ExperimentalTextApi::class)
object FlickType {
    val Display = FontFamily(Font(R.font.bebas_neue))
    val Body = FontFamily(
        Font(R.font.inter),
        Font(R.font.inter, weight = FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
        Font(R.font.inter, weight = FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
        Font(R.font.inter, weight = FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    )
    val Serif = FontFamily(
        Font(R.font.brawler_regular),
        Font(R.font.brawler_bold, FontWeight.Bold),
    )
}

val FlickGradient = Brush.verticalGradient(
    0f to FlickColors.Burgundy,
    0.30f to FlickColors.Burgundy,
    1f to FlickColors.BrightRed,
)
val FlickTitleGradient = Brush.horizontalGradient(listOf(FlickColors.Burgundy, Color(0xFFDF4444)))

private val FlickTypography = Typography(
    bodyLarge = TextStyle(fontFamily = FlickType.Body, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FlickType.Body, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = FlickType.Body, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = FlickType.Body, fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontFamily = FlickType.Display, fontSize = 28.sp),
)

@Composable
fun FlickTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = FlickColors.Red,
            onPrimary = FlickColors.White,
            secondary = FlickColors.GroupBurgundy,
            background = FlickColors.Cream,
            onBackground = FlickColors.Ink,
            surface = FlickColors.White,
            onSurface = FlickColors.Ink,
            outline = FlickColors.FieldRed,
            error = FlickColors.Burgundy,
        ),
        typography = FlickTypography,
        content = content,
    )
}
