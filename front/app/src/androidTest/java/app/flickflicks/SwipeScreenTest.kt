package app.flickflicks

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.flickflicks.model.Movie
import app.flickflicks.model.SwipeChoice
import app.flickflicks.ui.swipe.SwipeScreen
import app.flickflicks.ui.theme.FlickTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SwipeScreenTest {
    @get:Rule val ui = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val films = listOf(Movie(1, "First film", "", null), Movie(2, "Second film", "", null))

    @Test
    fun tappingThePosterTogglesTheSynopsisWithoutVoting() {
        val movie = films.first().copy(overview = "A guest arrives after midnight.")
        ui.setContent {
            FlickTheme { SwipeScreen(listOf(movie), emptySet(), false, null, {}) { _, _ -> error("Unexpected vote") } }
        }
        val poster = ui.onNodeWithContentDescription(movie.title, substring = true)
        poster.performTouchInput { click() }
        ui.onNodeWithText(movie.overview).assertIsDisplayed()
        poster.performTouchInput { click() }
        ui.onNodeWithText(movie.overview).assertDoesNotExist()
    }

    @Test
    fun waitingShowsTheCombinedVoteCount() {
        ui.setContent {
            FlickTheme {
                SwipeScreen(films, setOf(1L, 2L), false, null, {}, totalVotes = 3, memberCount = 2) { _, _ -> }
            }
        }
        ui.onNodeWithText(context.getString(R.string.night_progress, 3, 4)).assertIsDisplayed()
    }

    @Test
    fun bothVoteButtonsShowTheirSymbolBeforeInteraction() {
        ui.setContent { FlickTheme { SwipeScreen(films, emptySet(), false, null, {}, onVote = { _, _ -> }) } }
        for (label in listOf(R.string.swipe_pass, R.string.swipe_like)) {
            val pixels = ui.onNodeWithContentDescription(context.getString(label)).captureToImage().toPixelMap()
            // An empty circle has only the pale fill here. The outline is outside this square.
            val centerHasInk = (pixels.width / 3 until 2 * pixels.width / 3).any { x ->
                (pixels.height / 3 until 2 * pixels.height / 3).any { y ->
                    val color = pixels[x, y]
                    color.red < .3f && color.green < .3f && color.blue < .3f
                }
            }
            org.junit.Assert.assertTrue(context.getString(label), centerHasInk)
        }
    }

    @Test
    fun aRejectedVoteCanBeRetriedAndOnlyConfirmedVotesAdvanceTheDeck() {
        val votes = mutableStateOf(emptySet<Long>())
        val error = mutableStateOf<String?>(null)
        val submitted = mutableListOf<Pair<Long, SwipeChoice>>()
        ui.setContent {
            FlickTheme {
                SwipeScreen(films, votes.value, false, error.value, {}) { id, choice ->
                    error.value = null
                    submitted += id to choice
                }
            }
        }
        val like = ui.onNodeWithContentDescription(context.getString(R.string.swipe_like))
        val pass = ui.onNodeWithContentDescription(context.getString(R.string.swipe_pass))
        like.performClick()
        pass.assertIsNotEnabled().performTouchInput { click() }
        ui.runOnIdle {
            assertEquals(listOf(1L to SwipeChoice.LIKE), submitted)
            error.value = "Vote could not be saved"
        }
        ui.onNodeWithText("Vote could not be saved").assertIsDisplayed()
        ui.onNodeWithContentDescription("First film").assertIsDisplayed()
        pass.assertIsEnabled().performClick()
        ui.runOnIdle {
            assertEquals(listOf(1L to SwipeChoice.LIKE, 1L to SwipeChoice.PASS), submitted)
            votes.value = setOf(1L)
        }
        ui.onNodeWithContentDescription("Second film").assertIsDisplayed()
        like.assertIsEnabled()
    }

    @Test
    fun releasingAShortDragReturnsThePosterAndAFullSwipeSubmitsOnce() {
        val submitted = mutableListOf<Pair<Long, SwipeChoice>>()
        ui.setContent {
            FlickTheme {
                SwipeScreen(films, emptySet(), false, null, {}) { id, choice -> submitted += id to choice }
            }
        }
        val poster = ui.onNodeWithContentDescription("First film")
        poster.performTouchInput { swipe(center, center + Offset(width * .18f, 0f), 220) }
        ui.runOnIdle { assertEquals(0, submitted.size) }
        poster.performTouchInput { swipeLeft() }
        ui.runOnIdle { assertEquals(listOf(1L to SwipeChoice.PASS), submitted) }
        ui.onNodeWithContentDescription(context.getString(R.string.swipe_like)).assertIsNotEnabled()
    }
}
