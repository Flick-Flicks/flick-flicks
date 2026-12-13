package app.flickflicks.navigation

import app.flickflicks.model.CatalogOptions
import app.flickflicks.model.Connection
import app.flickflicks.model.Group
import app.flickflicks.model.Invitation
import app.flickflicks.model.InvitationStatus
import app.flickflicks.model.MatchAvailability
import app.flickflicks.model.Profile
import app.flickflicks.model.Session

internal sealed interface Destination {
    data object Welcome : Destination
    data object SignIn : Destination
    data object SignUp : Destination
    data object Home : Destination
    data object Settings : Destination
    data object CreateGroup : Destination
    data object Inbox : Destination
    data class InvitationDetails(val id: String) : Destination
    data class Lobby(val id: String) : Destination
}

internal data class InvitationResponseError(val invitationId: String, val message: String)

internal data class FlickUiState(
    val session: Session? = null,
    val sessionLoading: Boolean = true,
    val profile: Profile? = null,
    val profileLoading: Boolean = false,
    val profileError: String? = null,
    val destination: Destination = Destination.Welcome,
    val invitations: List<Invitation> = emptyList(),
    val invitationsLoading: Boolean = true,
    val invitationsError: String? = null,
    val invitationBannerIds: List<String> = emptyList(),
    private val seenInvitationIds: Set<String> = emptySet(),
    val invitationResponseError: InvitationResponseError? = null,
    val groups: List<Group> = emptyList(),
    val groupsError: String? = null,
    val group: Group? = null,
    val groupLoading: Boolean = false,
    val refreshingLobby: Boolean = false,
    val syncDelayed: Boolean = false,
    val groupError: String? = null,
    val catalogRegion: String? = null,
    val catalogOptions: CatalogOptions? = null,
    val catalogLoading: Boolean = false,
    val catalogError: String? = null,
    val votes: Set<Long>? = null,
    val votesError: String? = null,
    val availability: MatchAvailability? = null,
    val availabilityError: String? = null,
    val availabilityLoading: Boolean = false,
    val connections: List<Connection> = emptyList(),
    val sentInvitations: Map<String, InvitationStatus> = emptyMap(),
    val sentError: String? = null,
    val connectionsLoaded: Boolean = false,
    val connectionsError: String? = null,
    val friendDialog: Boolean = false,
    val searchResult: Connection? = null,
    val notificationsEnabled: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
    val message: String? = null,
) {
    val friends get() = connections.filter(Connection::isFriend)
    val followRequests get() = connections.filter { it.followsYou && !it.following }

    val invitation get() = (destination as? Destination.InvitationDetails)?.let { target ->
        invitations.firstOrNull { it.id == target.id }
    }

    val bannerInvitation: Invitation?
        get() {
            if (profile == null || profileLoading || profileError != null || friendDialog || destination == Destination.Inbox) return null
            val firstId = invitationBannerIds.firstOrNull() ?: return null
            return invitations.firstOrNull { it.id == firstId }
        }

    fun withConnections(updated: List<Connection>): FlickUiState {
        val pending = updated.filter { it.followsYou && !it.following }.map { "friend:" + it.username }
        val previous = followRequests.map { "friend:" + it.username }.toSet()
        val queue = invitationBannerIds.filter { !it.startsWith("friend:") || it in pending }
        return copy(connections = updated, connectionsLoaded = true, connectionsError = null,
            invitationBannerIds = queue + pending.filter { !friendDialog && it !in previous })
    }

    val bannerFriend: Connection?
        get() {
            if (profile == null || profileLoading || profileError != null || friendDialog) return null
            val id = invitationBannerIds.firstOrNull() ?: return null
            return followRequests.firstOrNull { id == "friend:" + it.username }
        }

    fun withInvitations(pending: List<Invitation>): FlickUiState {
        val currentIds = pending.mapTo(mutableSetOf()) { it.id }
        val queue = if (destination == Destination.Inbox) invitationBannerIds.filter { it.startsWith("friend:") } else {
            val newIds = currentIds.filter { it !in seenInvitationIds && it != (destination as? Destination.InvitationDetails)?.id }
            invitationBannerIds.filter { it.startsWith("friend:") || it in currentIds } + newIds
        }
        return copy(invitations = pending, invitationsLoading = false, invitationsError = null,
            invitationBannerIds = queue, seenInvitationIds = seenInvitationIds + currentIds,
            invitationResponseError = invitationResponseError?.takeIf { it.invitationId in currentIds })
    }
}
