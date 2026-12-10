package app.flickflicks

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.flickflicks.data.FlickRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * End-to-end movie night against the Firebase emulators started with `npm start` in back/.
 * The first account uses the UI; the second one plays through its own repository.
 */
@RunWith(AndroidJUnit4::class)
class MovieNightTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @After fun signOut() = FlickRepository.get(context).signOut()

    private fun waitFor(description: String) = ui.waitUntil(45_000) {
        ui.onAllNodes(hasContentDescription(description) or hasText(description)).fetchSemanticsNodes().isNotEmpty()
    }
    private fun tap(description: String) {
        waitFor(description)
        val node = ui.onNodeWithContentDescription(description)
        // Some screens (the swipe deck) do not scroll.
        try { node.performScrollTo() } catch (_: AssertionError) {}
        node.performClick()
    }
    private fun type(field: String, text: String) = ui.onNodeWithTag(field).performScrollTo().performTextInput(text)

    @Test fun twoFriendsMatchOnAMovie() {
        val owner = FlickRepository.get(context)
        owner.signOut()
        val tag = UUID.randomUUID().toString().filter { it.isLetterOrDigit() }.take(8)
        val me = "host_$tag"
        val friendName = "guest_$tag"

        // The second account, with its username, follows the first one in advance.
        val friend = FlickRepository.localClient(context, "guest-$tag")
        runBlocking {
            friend.register("$friendName@example.test", "Demo-Films-123")
            friend.createProfile(friendName)
        }

        tap("Sign up")
        type("Username", me)
        type("Email", "$me@example.test")
        type("Password", "Demo-Films-123")
        type("Confirm Password", "Demo-Films-123")
        tap("Sign up")
        waitFor("Create a lobby")

        runBlocking {
            owner.setFollow(friendName, true)
            friend.setFollow(me, true)
        }

        tap("Create a lobby")
        type("Group name", "Cine $tag")
        tap(friendName)
        tap("Create a group")
        waitFor("Players (1)")

        val nightId = runBlocking {
            withTimeout(45_000) {
                val invitation = friend.pendingInvitations(friend.currentUid!!).first { it.isNotEmpty() }.single()
                friend.respond(invitation.id, accept = true)
            }
        }
        waitFor("Players (2)")
        tap("Start the vote")
        tap("Like")

        // Wait through the UI clock so the card animation runs and the vote reaches the server.
        val round = runBlocking { withTimeout(45_000) { friend.night(nightId).first { it != null }!!.round } }
        var liked: Long? = null
        ui.waitUntil(45_000) {
            liked = runBlocking { withTimeoutOrNull(2_000) { owner.myVotes(nightId, owner.currentUid!!, round).first().firstOrNull() } }
            liked != null
        }
        runBlocking { friend.vote(nightId, liked!!, like = true) }
        ui.waitUntil(45_000) { ui.onAllNodes(hasText("TONIGHT'S MOVIE")).fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithTag("matchTitle").performScrollTo()
    }
}
