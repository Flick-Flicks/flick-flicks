package app.flickflicks.ui.theme

import androidx.compose.material3.MaterialTheme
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

/** Colours measured on the Figma mock-up (file "Flick-flicks"). */
object Flick {
    val Maroon = Color(0xFF792525)
    val Coral = Color(0xFFDF4545)
    val Crimson = Color(0xFFB13131)
    val Brick = Color(0xFFA22B2B)
    val Wine = Color(0xFF852D3E)
    val Cream = Color(0xFFF7F3EE)
    val CardCream = Color(0xFFFFFAF6)
    val Ink = Color(0xFF302324)
    val InkDeep = Color(0xFF352621)
    val InkMenu = Color(0xFF2E1C1A)
    val Muted = Color(0xFF5D504B)
    val Placeholder = Color(0xFF776B69)
    val PlaceholderGrey = Color(0xFF6C6C6C)
    val Line = Color(0xFFE9DFD8)
    val CardLine = Color(0xFFDDCAC2)
    val MenuLine = Color(0xFFE0B1AD)
    val MenuSelected = Color(0xFFFBEFED)
    val SettingsGrey = Color(0xFFD9D9D9)
    val ToggleTrack = Color(0xFFCACACA)
    val SubtleText = Color(0xFF6C6464)
    val Like = Color(0xFFDC7373)
    val HomeIndicator = Color(0xFF392B2B)

    /** Background of the welcome screen: dark maroon at the top, coral at the bottom. */
    val WelcomeGradient = Brush.verticalGradient(0.26f to Maroon, 1f to Coral)
    /** Background of the sign-in and sign-up headers. */
    val HeaderGradient = Brush.verticalGradient(listOf(Maroon, Coral))
    /** Horizontal gradient of the primary auth buttons and the page titles. */
    val ButtonGradient = Brush.horizontalGradient(listOf(Maroon, Color(0xFFDF4545)))

    /** Avatar colours of the "Invite Friends" grid, as (background, letter). */
    val AvatarColors = listOf(
        Color(0xFFE8E2EE) to Color(0xFF655574),
        Color(0xFFF4E1D8) to Color(0xFF9A5037),
        Color(0xFFDCE8DF) to Color(0xFF42634C),
        Color(0xFFE7E2F1) to Color(0xFF6A5685),
        Color(0xFFE5EBD7) to Color(0xFF5C6A39),
        Color(0xFFE4E6EC) to Color(0xFF536079),
    )
}

val Bebas = FontFamily(Font(R.font.bebas_neue))
val Brawler = FontFamily(
    Font(R.font.brawler_regular, FontWeight.Normal),
    Font(R.font.brawler_bold, FontWeight.Bold),
)
@OptIn(ExperimentalTextApi::class)
private fun inter(weight: Int) = Font(
    R.font.inter, FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)
val Inter = FontFamily(inter(400), inter(500), inter(600), inter(700))

object FlickType {
    val Display = TextStyle(fontFamily = Bebas, fontSize = 56.sp, lineHeight = 60.sp)
    val PageTitle = TextStyle(fontFamily = Bebas, fontSize = 44.sp, lineHeight = 48.sp)
    val AuthTitle = TextStyle(fontFamily = Bebas, fontSize = 40.sp, lineHeight = 48.sp)
    val Brand = TextStyle(fontFamily = Bebas, fontSize = 32.sp, lineHeight = 38.sp)
    val AuthButton = TextStyle(fontFamily = Bebas, fontSize = 24.sp, lineHeight = 29.sp)
    val BebasButton = TextStyle(fontFamily = Bebas, fontSize = 20.sp, lineHeight = 24.sp)
    val Arrow = TextStyle(fontFamily = Brawler, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 44.sp)
    val Field = TextStyle(fontFamily = Brawler, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 16.sp)
    val BrawlerSmall = TextStyle(fontFamily = Brawler, fontSize = 12.sp, lineHeight = 15.sp)
    val BrawlerBold = TextStyle(fontFamily = Brawler, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 15.sp)
    val BrawlerTiny = TextStyle(fontFamily = Brawler, fontSize = 10.sp, lineHeight = 12.sp)
    val Menu = TextStyle(fontFamily = Brawler, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 17.sp)
    val Body = TextStyle(fontFamily = Inter, fontSize = 15.sp, lineHeight = 23.sp)
    val Input = TextStyle(fontFamily = Inter, fontSize = 15.sp, lineHeight = 21.sp)
    val Button = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp)
    val Section = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp)
    val CardTitle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 27.sp)
    val Label = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 1.2.sp)
    val Chip = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 19.sp)
    val Initial = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 18.sp)
    val Small = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 18.sp)
}

@Composable
fun FlickTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Flick.Brick, onPrimary = Color.White, secondary = Flick.Maroon,
            background = Flick.Cream, surface = Color.White, onSurface = Flick.Ink, error = Flick.Crimson,
        ),
        content = content,
    )
}
