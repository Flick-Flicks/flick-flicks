package app.flickflicks

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.flickflicks.model.CatalogOption
import app.flickflicks.model.CatalogOptions
import app.flickflicks.model.MovieFilters
import app.flickflicks.ui.lobby.LobbyCatalog
import app.flickflicks.ui.lobby.MovieFilterDialog
import app.flickflicks.ui.theme.FlickTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MovieFilterDialogTest {
    @get:Rule val ui = createComposeRule()

    @Test
    fun changingCountryDropsOldServicesAndOnlyAppliesValidFilters() {
        val initial = MovieFilters(genres = listOf(18), providers = listOf(4), originalLanguage = "fr")
        var saved: MovieFilters? = null
        ui.setContent {
            var region by remember { mutableStateOf("FR") }
            val service = if (region == "FR") CatalogOption(4, "Paris Cinema") else CatalogOption(7, "Seoul Cinema")
            val options = CatalogOptions(region, listOf(CatalogOption(18, "Drama"), CatalogOption(35, "Comedy")), listOf(service))
            val catalog = LobbyCatalog(options, false, null, load = { region = it }, retry = {})
            FlickTheme { MovieFilterDialog(initial, catalog, onDismiss = {}, onSave = { saved = it }) }
        }

        ui.onNodeWithText("Genres").performScrollTo().performClick()
        ui.onNodeWithText("Comedy").performClick()
        ui.onNodeWithText("Done").performClick()
        ui.onNodeWithText("Where are you watching?").performScrollTo().performClick()
        ui.onNode(hasText("Search") and hasSetTextAction()).performTextReplacement("KR")
        val countryName = Locale.Builder().setRegion("KR").build().getDisplayCountry(Locale.ENGLISH)
        ui.onNodeWithText(countryName).performClick()
        ui.onNodeWithText("Any service").performScrollTo().performClick()
        ui.onNodeWithText("Paris Cinema").assertDoesNotExist()
        ui.onNodeWithText("Seoul Cinema").performClick()
        ui.onNodeWithText("Done").performClick()

        val runtime = ui.onNode(hasText("Maximum runtime (minutes)") and hasSetTextAction())
        runtime.performScrollTo().performTextReplacement("601")
        ui.onNodeWithText("Apply filters").assertIsNotEnabled()
        runtime.performTextReplacement("90")
        ui.onNodeWithText("Apply filters").performClick()
        ui.runOnIdle {
            assertEquals(initial.copy(region = "KR", providers = listOf(7), genres = listOf(18, 35), maxMinutes = 90), saved)
        }
    }
}
