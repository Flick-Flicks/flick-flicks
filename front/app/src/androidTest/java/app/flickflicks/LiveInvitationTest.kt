package app.flickflicks

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.flickflicks.data.FlickRepository
import app.flickflicks.model.InvitationStatus
import com.google.firebase.FirebaseApp
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LiveInvitationTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun guestDeclinesFromInboxAndAcceptsNextInviteFromBanner() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue(FirebaseApp.getApps(context).none { it.name == FirebaseApp.DEFAULT_APP_NAME })
        val tag = UUID.randomUUID().toString().take(8)
        val ownerName = "host_$tag"
        val guestName = "guest_$tag"
        val password = "Film-Night-123"
        val host = FlickRepository.localClient(context, "invite-host-$tag")
        val guest = FlickRepository.create(context)

        fun waitFor(text: String) = ui.waitUntil(60_000) {
            ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }

        try {
            firebase { guest.signOut() }
            firebase { host.signUp(ownerName, "$ownerName@example.test", password) }
            firebase { guest.signUp(guestName, "$guestName@example.test", password) }
            firebase { host.setFollow(guestName, true) }
            firebase { guest.setFollow(ownerName, true) }
            val guestId = firebase { requireNotNull(guest.session.first { it != null }).uid }
            val joinLabel = context.getString(R.string.lobby_join)
            waitFor(joinLabel)
            ui.onNodeWithText(joinLabel).performClick()
            waitFor(context.getString(R.string.lobby_invitation_none))

            val firstName = "Friday $tag"
            val firstGroup = firebase { host.createGroup(firstName, UUID.randomUUID().toString()) }
            firebase { host.inviteFriend(firstGroup, guestName) }
            waitFor(firstName)
            ui.onNodeWithContentDescription(context.getString(R.string.invitation_decline_named, firstName))
                .performScrollTo().performClick()
            waitFor(context.getString(R.string.lobby_invitation_none))
            assertEquals(InvitationStatus.DECLINED, firebase { host.inviteFriend(firstGroup, guestName) })
            ui.onNodeWithContentDescription(context.getString(R.string.back)).performClick()
            waitFor(joinLabel)

            val secondName = "Saturday $tag"
            val secondGroup = firebase { host.createGroup(secondName, UUID.randomUUID().toString()) }
            firebase { host.inviteFriend(secondGroup, guestName) }
            waitFor(secondName)
            val accept = hasText(context.getString(R.string.invitation_banner_accept)) and
                hasAnyAncestor(hasTestTag("invitation-banner"))
            ui.onNode(accept).performClick()
            waitFor(context.getString(R.string.lobby_waiting_hint))
            firebase { host.group(secondGroup).first { room -> room?.members?.contains(guestId) == true } }
            firebase { host.startSession(secondGroup) }
            val voting = firebase { requireNotNull(host.group(secondGroup).first { it?.movies?.isNotEmpty() == true }) }
            assertEquals(50, voting.movies.map { it.movieId }.distinct().size)
        } finally {
            try {
                firebase { if (guest.session.value?.email == "$guestName@example.test") guest.deleteAccount(password) }
            } finally {
                firebase { if (host.session.value?.email == "$ownerName@example.test") host.deleteAccount(password) }
            }
        }
    }

    private fun <T> firebase(block: suspend () -> T): T = runBlocking { withTimeout(90_000) { block() } }
}
