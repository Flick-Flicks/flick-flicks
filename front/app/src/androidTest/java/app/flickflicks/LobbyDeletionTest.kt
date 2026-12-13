package app.flickflicks

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.flickflicks.model.Group
import app.flickflicks.model.GroupStatus
import app.flickflicks.model.MovieFilters
import app.flickflicks.ui.lobby.MyLobbiesDialog
import app.flickflicks.ui.theme.FlickTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LobbyDeletionTest {
    @get:Rule val ui = createComposeRule()

    @Test
    fun swipingAnOwnedLobbyRevealsTrashAndConfirmingRemovesOnlyThatLobby() {
        val host = Group("mine", "Friday night", "alice", listOf("alice", "sam"), GroupStatus.MATCHED,
            emptyList(), null, 1, MovieFilters())
        val joined = host.copy(id = "joined", name = "Sam’s lobby", ownerUid = "sam")
        val deletions = mutableListOf<String>()
        var opened: String? = null
        ui.setContent {
            var groups by remember { mutableStateOf(listOf(host, joined)) }
            FlickTheme {
                MyLobbiesDialog(
                    groups = groups, ownerUid = "alice", busy = false, actionError = null,
                    onOpen = { opened = it }, onDelete = { id ->
                        deletions.add(id)
                        groups = groups.filterNot { it.id == id }
                    }, onDismiss = {},
                )
            }
        }
        ui.onNodeWithText(joined.name).performTouchInput { swipeLeft() }
        ui.onNodeWithContentDescription("Delete " + joined.name).assertDoesNotExist()
        ui.onNodeWithText(joined.name).performClick()
        ui.runOnIdle { assertEquals(joined.id, opened) }

        val ownedRow = ui.onNodeWithText(host.name)
        val trash = ui.onNodeWithContentDescription("Delete " + host.name)
        trash.assertDoesNotExist()
        ownedRow.performTouchInput { swipeLeft() }
        trash.assertIsDisplayed().performClick()
        ui.onNodeWithText("Keep lobby").performClick()
        ui.runOnIdle { assertEquals(emptyList<String>(), deletions) }
        trash.performClick()
        ui.onNodeWithText("Delete lobby").performClick()
        ui.runOnIdle { assertEquals(listOf(host.id), deletions) }
        ownedRow.assertDoesNotExist()
        ui.onNodeWithText(joined.name).assertIsDisplayed()
    }
}
