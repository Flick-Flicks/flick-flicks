package app.flickflicks

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.flickflicks.ui.lobby.FriendRequestRow
import app.flickflicks.ui.theme.FlickTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FriendRequestRowTest {
    @get:Rule val ui = createComposeRule()

    @Test fun iconButtonsIdentifyTheRequesterAndSendTheRightResponse() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val replies = mutableListOf<Pair<String, Boolean>>()
        val names = listOf("clara", "max", "pending")
        ui.setContent {
            FlickTheme {
                Column {
                    names.forEach { name ->
                        FriendRequestRow(name, busy = name == "pending") { sender, accept ->
                            replies.add(sender to accept)
                        }
                    }
                }
            }
        }
        val accept = ui.onNodeWithContentDescription(context.getString(R.string.friend_accept_named, "clara"))
        val decline = ui.onNodeWithContentDescription(context.getString(R.string.friend_decline_named, "max"))
        for (button in listOf(accept, decline)) {
            button.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        }
        for (label in listOf(R.string.friend_accept_named, R.string.friend_decline_named)) {
            ui.onNodeWithContentDescription(context.getString(label, "pending")).assertIsNotEnabled()
        }
        ui.runOnIdle { assertEquals(listOf("clara" to true, "max" to false), replies) }
    }
}
