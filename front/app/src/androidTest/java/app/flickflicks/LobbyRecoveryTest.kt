package app.flickflicks

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.flickflicks.data.FirebaseServices
import app.flickflicks.data.FlickRepository
import app.flickflicks.model.GroupStatus
import app.flickflicks.model.SwipeChoice
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LobbyRecoveryTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun hostSeesJoinAndCanStartAndMatchWhileWatchIsDisconnected() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue(FirebaseApp.getApps(context).none { it.name == FirebaseApp.DEFAULT_APP_NAME })
        val tag = UUID.randomUUID().toString().take(8)
        val host = FlickRepository.create(context)
        val guest = FlickRepository.localClient(context, "recovery-guest-$tag")
        val hostDb = FirebaseFirestore.getInstance(FirebaseApp.getInstance(FirebaseServices.EMULATOR_APP))
        val hostName = "host_$tag"
        val guestName = "guest_$tag"
        val password = "Film-Night-123"
        val name = "Recovery $tag"
        fun waitFor(text: String) = ui.waitUntil(20_000) {
            ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }

        try {
            val invitation = firebase {
                host.signOut()
                host.signUp(hostName, "$hostName@example.test", password)
                guest.signUp(guestName, "$guestName@example.test", password)
                host.setFollow(guestName, true)
                guest.setFollow(hostName, true)
                val groupId = host.createGroup(name, UUID.randomUUID().toString())
                host.inviteFriend(groupId, guestName)
                val guestId = requireNotNull(guest.session.first { it != null }).uid
                guest.invitations(guestId).first { it.isNotEmpty() }.single()
            }
            val list = context.getString(R.string.lobby_yours)
            ui.waitUntil(20_000) { ui.onAllNodesWithContentDescription(list).fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithContentDescription(list).performClick()
            ui.onNodeWithText(name).performClick()
            waitFor(context.getString(R.string.invite_pending))
            val start = ui.onNodeWithText(context.getString(R.string.lobby_start_vote))
            start.assertIsNotEnabled()

            // Only disable this test host's Firestore channel. HTTPS and the guest stay online.
            firebase { hostDb.disableNetwork().await() }
            firebase { guest.respondToInvitation(invitation.id, true) }
            waitFor(context.resources.getQuantityString(R.plurals.lobby_member_count, 2, 2))
            start.assertIsEnabled().performScrollTo().performClick()
            val movie = firebase {
                val group = guest.group(invitation.groupId).first { it?.status == GroupStatus.VOTING }
                requireNotNull(group).run { votingOrder(ownerUid).first() }
            }
            val like = context.getString(R.string.swipe_like)
            ui.waitUntil(20_000) { ui.onAllNodesWithContentDescription(like).fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithContentDescription(like).performClick()
            firebase { guest.submitSwipe(invitation.groupId, movie.movieId, SwipeChoice.LIKE) }
            waitFor(context.getString(R.string.lobby_match_title).uppercase(Locale.ROOT))
            firebase {
                hostDb.enableNetwork().await()
                val restored = host.group(invitation.groupId).first { it?.status == GroupStatus.MATCHED }
                assertEquals(movie.movieId, restored?.matchedMovieId)
            }
            ui.onNodeWithText(movie.title).assertExists()
        } finally {
            firebase { hostDb.enableNetwork().await() }
            try {
                firebase { if (guest.session.value?.email == "$guestName@example.test") guest.deleteAccount(password) }
            } finally {
                firebase { if (host.session.value?.email == "$hostName@example.test") host.deleteAccount(password) }
            }
        }
    }

    private fun <T> firebase(action: suspend () -> T): T = runBlocking { withTimeout(60_000) { action() } }
}
