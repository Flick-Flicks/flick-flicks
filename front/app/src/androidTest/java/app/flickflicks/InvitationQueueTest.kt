package app.flickflicks

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.flickflicks.model.Invitation
import app.flickflicks.model.Profile
import app.flickflicks.navigation.Destination
import app.flickflicks.navigation.FlickUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InvitationQueueTest {
    private val first = Invitation("first", "group-a", "Movie night", "alice")
    private val second = Invitation("second", "group-b", "Sunday films", "robin")
    private val home = FlickUiState(destination = Destination.Home, profile = Profile("sam"))

    @Test
    fun dismissedFriendRemainsInDirectoryAndNextNoticeAdvances() {
        val a = app.flickflicks.model.Connection("laurent", followsYou = true)
        val b = app.flickflicks.model.Connection("doha", followsYou = true)
        val queued = home.withConnections(listOf(a)).withInvitations(listOf(first)).withConnections(listOf(a, b))
        assertEquals(a, queued.bannerFriend)
        val skipped = queued.copy(invitationBannerIds = queued.invitationBannerIds.drop(1)).withConnections(listOf(a, b))
        assertEquals(listOf(a, b), skipped.followRequests)
        assertEquals(first, skipped.bannerInvitation)
        assertEquals(b, skipped.withInvitations(emptyList()).bannerFriend)
    }

    @Test
    fun aNewArrivalQueuesBehindTheBannerAndADismissedInvitationStaysInTheInbox() {
        val queued = home.withInvitations(listOf(first)).withInvitations(listOf(second, first))
        assertEquals(first, queued.bannerInvitation)
        val dismissed = queued.copy(invitationBannerIds = queued.invitationBannerIds - first.id)
        assertEquals(second, dismissed.bannerInvitation)
        assertEquals(listOf(second, first), dismissed.invitations)

        val renamed = second.copy(groupName = "Friday films")
        val updated = dismissed.withInvitations(listOf(renamed, first))
        assertEquals(listOf(second.id), updated.invitationBannerIds)
        assertEquals(renamed, updated.bannerInvitation)
        val answeredElsewhere = updated.withInvitations(listOf(first))
        assertNull(answeredElsewhere.bannerInvitation)
        assertNull(answeredElsewhere.withInvitations(emptyList()).withInvitations(listOf(first)).bannerInvitation)
    }

    @Test
    fun readingTheInboxDoesNotReplayItsInvitationsOnTheNextScreen() {
        val read = home.copy(destination = Destination.Inbox).withInvitations(listOf(first))
        assertNull(read.bannerInvitation)
        val backHome = read.copy(destination = Destination.Home).withInvitations(listOf(second, first))
        assertEquals(second, backHome.bannerInvitation)
        assertNull(backHome.copy(profile = null).bannerInvitation)
    }
}
