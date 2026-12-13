package app.flickflicks

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.flickflicks.ui.lobby.BannerNotice
import app.flickflicks.ui.lobby.InvitationBannerHost
import app.flickflicks.ui.theme.FlickTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FriendBannerTimingTest {
    @get:Rule val ui = createComposeRule()

    @Test fun eachRequestExpiresWithinFiveSecondsAndShowsTheNext() {
        val notices = listOf(BannerNotice("friend:a", "Request A", "First"), BannerNotice("friend:b", "Request B", "Second"))
        ui.mainClock.autoAdvance = false
        ui.setContent {
            var index by remember { mutableIntStateOf(0) }
            FlickTheme {
                InvitationBannerHost(notices.getOrNull(index), false, null, { _, _ -> error("Unexpected response") },
                    { id -> if (id == notices.getOrNull(index)?.id) index++ })
            }
        }
        ui.mainClock.advanceTimeBy(250)
        ui.onNodeWithText("Request A").assertIsDisplayed()
        ui.mainClock.advanceTimeBy(5000)
        ui.onNodeWithText("Request A").assertDoesNotExist()
        ui.onNodeWithText("Request B").assertIsDisplayed()
        ui.mainClock.advanceTimeBy(5000)
        ui.onNodeWithText("Request B").assertDoesNotExist()
    }
}
