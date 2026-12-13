package app.flickflicks.notifications

import app.flickflicks.model.Connection
import app.flickflicks.model.Invitation
import app.flickflicks.model.Session
import app.flickflicks.navigation.FlickUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InboxNotificationObserverTest {
    private val ready = FlickUiState(session = Session("receiver", null), notificationsEnabled = true)
        .withConnections(emptyList()).withInvitations(emptyList())
    private val request = Connection("alice", followsYou = true, uid = "sender")
    private val invite = Invitation("invite", "group", "Movie night", "alice")
    private val friendTag = "friend:receiver:sender"
    private val sent = mutableListOf<Pair<String, Boolean>>()
    private val cleared = mutableListOf<String>()
    private fun observer(local: Boolean = true) = InboxNotificationObserver(local, { uid, id, friend ->
        assertEquals("receiver", uid)
        sent.add(id to friend)
    }, cleared::add)

    @Test fun newBackgroundRequestsAndInvitesArePostedOnceAndCanBeSentAgain() {
        val observer = observer()
        observer.update(ready, appVisible = true)
        val pending = ready.withConnections(listOf(request)).withInvitations(listOf(invite))
        observer.update(pending, appVisible = false)
        observer.update(pending.copy(message = "refresh"), appVisible = false)
        assertEquals(listOf(friendTag to true, "invite" to false), sent)
        observer.update(ready, appVisible = false)
        assertEquals(listOf(friendTag, "invite"), cleared)
        observer.update(pending, appVisible = false)
        assertEquals(4, sent.size)
    }

    @Test fun foregroundRequestsAndInvitesStayInTheTrayWithoutReplayingOldRequests() {
        val observer = observer()
        val loading = FlickUiState(session = ready.session, notificationsEnabled = true)
        observer.update(loading, appVisible = false)
        observer.update(ready.withConnections(listOf(request)), appVisible = false)
        observer.update(ready, appVisible = true)
        assertTrue(sent.isEmpty())
        val pending = ready.withConnections(listOf(request)).withInvitations(listOf(invite))
        observer.update(pending, appVisible = true)
        observer.update(pending, appVisible = false)
        assertEquals(listOf(friendTag to true, "invite" to false), sent)
    }

    @Test fun restoredInboxDeliversOnlyChangesSinceTheListenerStopped() {
        val old = InboxSnapshot("receiver", true, setOf(friendTag), setOf("handled"))
        val current = InboxSnapshot("receiver", true, setOf(friendTag), setOf("new"))
        val observer = observer()
        observer.update(old, false)
        observer.update(current, false)
        observer.update(current, false)
        assertEquals(listOf("new" to false), sent)
        assertEquals(listOf("handled"), cleared)
    }

    @Test fun cloudForegroundLobbyUsesTheInboxWhileFriendRequestsUseFcm() {
        val cloud = observer(local = false)
        cloud.update(ready, true)
        cloud.update(ready.withConnections(listOf(request)).withInvitations(listOf(invite)), true)
        assertEquals(listOf("invite" to false), sent)
    }

    @Test fun preferencesAndAccountChangesPreventReplayAndCloudUsesItsOwnTransport() {
        val pending = ready.withInvitations(listOf(invite))
        val observer = observer()
        observer.update(ready.copy(notificationsEnabled = false), false)
        observer.update(pending.copy(notificationsEnabled = false), false)
        observer.update(pending, false)
        observer.update(ready.copy(session = Session("other", null)), false)
        assertEquals(listOf("invite"), cleared)
        val cloud = observer(local = false)
        cloud.update(ready, false)
        cloud.update(pending, false)
        assertTrue(sent.isEmpty())
    }
}
