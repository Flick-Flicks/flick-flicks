package app.flickflicks.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.flickflicks.data.FlickRepository
import app.flickflicks.model.GroupStatus
import app.flickflicks.model.InvitationStatus
import app.flickflicks.model.MovieFilters
import app.flickflicks.model.SwipeChoice
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class FlickViewModel(private val repository: FlickRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(FlickUiState())
    val state = mutableState.asStateFlow()
    private val lobbySync = LobbySync(mutableState, repository.isLocal, repository::lobbyState)
    private val backStack = mutableListOf<Destination>()
    private var accountJob: Job? = null
    private var catalogJob: Job? = null
    private var groupJob: Job? = null
    private var sentJob: Job? = null
    private var votesJob: Job? = null
    private var availabilityJob: Job? = null
    private var creationRequestId: String? = null
    private var pendingInvitation: String? = null

    init {
        viewModelScope.launch {
            repository.session.collect { session ->
                val previous = state.value
                if (previous.session?.uid == session?.uid && !previous.sessionLoading) {
                    change { copy(session = session) }
                    return@collect
                }
                accountJob?.cancel()
                catalogJob?.cancel()
                creationRequestId = null
                stopObservingGroup()
                backStack.clear()
                if (session == null) {
                    mutableState.value = FlickUiState(sessionLoading = false)
                } else {
                    change {
                        FlickUiState(
                            session = session,
                            sessionLoading = false,
                            profileLoading = true,
                            destination = if (busy) destination else Destination.Home,
                            busy = busy,
                        )
                    }
                    observeAccount(session.uid)
                }
            }
        }
        viewModelScope.launch {
            repository.pushEnabled.collect { enabled -> change { copy(notificationsEnabled = enabled) } }
        }
    }

    private fun observeAccount(uid: String) {
        accountJob?.cancel()
        accountJob = viewModelScope.launch {
            launch {
                observe(repository.profile(uid), onError = { copy(profileError = it, profileLoading = false) }) { profile ->
                    change { copy(profile = profile, profileError = null, profileLoading = false) }
                    if (profile != null) openPendingInvitation()
                }
            }
            launch {
                observe(repository.connections(uid), onError = { copy(connectionsError = it) }) { connections ->
                    change { if (session?.uid == uid) withConnections(connections) else this }
                }
            }
            launch { observeGroupList(uid) }
            launch {
                observe(repository.invitations(uid), onError = { copy(invitationsError = it, invitationsLoading = false) }) { invitations ->
                    change { if (session?.uid == uid) withInvitations(invitations) else this }
                    openPendingInvitation()
                }
            }
        }
    }

    private suspend fun observeGroupList(uid: String) {
        observe(repository.groups(uid), onError = { copy(groupsError = it) }) { groups ->
            change { copy(groups = groups, groupsError = null) }
        }
    }

    fun retryAccount() {
        val uid = state.value.session?.uid ?: return
        change { copy(profileLoading = true, profileError = null, invitationsError = null, invitationsLoading = true) }
        observeAccount(uid)
    }

    fun loadCatalog(region: String) {
        val current = state.value
        if (current.session == null || (region == current.catalogRegion &&
                (current.catalogLoading || current.catalogOptions != null))) return
        catalogJob?.cancel()
        change { copy(catalogRegion = region, catalogOptions = null, catalogLoading = true, catalogError = null) }
        catalogJob = viewModelScope.launch {
            try {
                val result = repository.getCatalogOptions(region)
                change { copy(catalogOptions = result, catalogLoading = false) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                change { copy(catalogError = error.userMessage("Unable to load movie filters."), catalogLoading = false) }
            }
        }
    }

    fun retryCatalog() {
        state.value.catalogRegion?.let(::loadCatalog)
    }

    fun open(destination: Destination) {
        if (state.value.busy || state.value.destination == destination) return
        if (destination == Destination.CreateGroup) creationRequestId = null
        navigate(destination)
    }

    fun back() {
        if (state.value.busy) return
        if (state.value.friendDialog) {
            closeFriendSearch()
            return
        }
        val previous = backStack.removeLastOrNull() ?: if (state.value.profile != null) Destination.Home else Destination.Welcome
        setDestination(previous)
    }

    private fun navigate(destination: Destination) {
        if (state.value.destination == destination) return
        backStack.add(state.value.destination)
        setDestination(destination)
    }

    private fun goHome() {
        backStack.clear()
        setDestination(Destination.Home)
    }

    private fun setDestination(destination: Destination) {
        if (state.value.destination is Destination.Lobby) stopObservingGroup()
        change {
            copy(destination = destination, error = null, message = null, group = null, votes = null,
                invitationBannerIds = when (destination) {
                    Destination.Inbox -> invitationBannerIds.filter { it.startsWith("friend:") }
                    is Destination.InvitationDetails -> invitationBannerIds - destination.id
                    else -> invitationBannerIds
                },
                sentInvitations = emptyMap(), sentError = null,
                refreshingLobby = false, syncDelayed = false,
                groupError = null, votesError = null, availability = null, availabilityError = null,
                availabilityLoading = false, friendDialog = false, searchResult = null)
        }
        if (destination is Destination.Lobby) watchGroup(destination.id)
    }

    fun signIn(login: String, password: String) = perform("Unable to sign in.") {
        repository.signIn(login, password)
        goHome()
    }

    fun signUp(username: String, email: String, password: String) = perform("Unable to create your account.") {
        repository.signUp(username, email, password)
        goHome()
    }

    fun completeProfile(username: String) = perform("Unable to save your username.") {
        repository.createProfile(username)
        goHome()
    }

    fun resetPassword(email: String) = perform("Unable to send a password reset email.") {
        repository.resetPassword(email)
        change { copy(message = "If an account uses that email, a reset link will be sent.") }
    }

    fun signOut() = perform("Unable to sign out.") { repository.signOut() }

    fun deleteAccount(password: String) = perform("Unable to delete your account.") { repository.deleteAccount(password) }

    fun updateDisplayName(name: String) = perform("Unable to update your profile.") { repository.updateDisplayName(name) }

    fun setNotificationsEnabled(enabled: Boolean) = perform("Unable to update notifications.") { repository.setPushEnabled(enabled) }

    fun notificationPermissionDenied(message: String) {
        change { copy(error = message) }
    }

    fun openNotification(id: String) {
        pendingInvitation = id
        openPendingInvitation()
    }

    private fun openPendingInvitation() {
        val id = pendingInvitation ?: return
        val current = state.value
        if (current.profile == null || current.invitationsLoading || current.busy) return
        pendingInvitation = null
        goHome()
        if (id == "friends") openFriendSearch() else {
            navigate(Destination.Inbox)
            navigate(Destination.InvitationDetails(id))
        }
    }

    fun dismissInvitationBanner(invitationId: String) {
        change { copy(invitationBannerIds = invitationBannerIds - invitationId) }
    }

    fun respondToInvitation(invitationId: String, accept: Boolean) {
        val current = state.value
        val uid = current.session?.uid ?: return
        if (current.busy || current.invitations.none { it.id == invitationId }) return
        val fallback = "Unable to respond to the invitation."
        perform(fallback) {
            change { copy(invitationResponseError = null) }
            val groupId = try {
                repository.respondToInvitation(invitationId, accept)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                change { if (session?.uid == uid && invitations.any { it.id == invitationId }) {
                    copy(invitationResponseError = InvitationResponseError(invitationId, error.userMessage(fallback)))
                } else this }
                return@perform
            }
            if (state.value.session?.uid != uid) return@perform
            change { withInvitations(invitations.filterNot { it.id == invitationId }) }
            val inDetails = (state.value.destination as? Destination.InvitationDetails)?.id == invitationId
            if (accept) {
                if (inDetails) goHome()
                navigate(Destination.Lobby(groupId))
            } else if (inDetails) {
                if (backStack.lastOrNull() == Destination.Inbox) backStack.removeAt(backStack.lastIndex)
                setDestination(Destination.Inbox)
            }
        }
    }

    fun openFriendSearch() {
        change { copy(friendDialog = true, searchResult = null, error = null,
            invitationBannerIds = invitationBannerIds.filterNot { it.startsWith("friend:") }) }
    }

    fun closeFriendSearch() {
        if (!state.value.busy) change { copy(friendDialog = false, searchResult = null, error = null) }
    }

    fun respondToFriend(username: String, accept: Boolean) = perform("Unable to respond to this friend request.") {
        repository.respondToFriend(username, accept)
        dismissInvitationBanner("friend:" + username)
        if (!accept) change { copy(searchResult = searchResult?.takeUnless { it.username == username }) }
    }

    fun searchUser(username: String) = perform("Unable to find that username.") {
        change { copy(searchResult = null) }
        val result = repository.searchUser(username)
        change { copy(searchResult = result) }
    }

    fun setFollow(username: String, following: Boolean) = perform("Unable to update this connection.") {
        val result = repository.setFollow(username, following)
        change { copy(searchResult = result) }
    }

    fun createGroup(name: String, filters: MovieFilters, friends: List<String>) = perform("Unable to finish creating the lobby.") {
        val previousRequestId = creationRequestId
        val requestId = previousRequestId ?: UUID.randomUUID().toString().also { creationRequestId = it }
        val id = repository.createGroup(name, requestId, filters)
        creationRequestId = null

        val failed = mutableListOf<String>()
        val setupError = try {
            if (previousRequestId != null) {
                repository.renameGroup(id, name)
                repository.updateFilters(id, filters)
            }
            for (username in friends) {
                try {
                    val status = repository.inviteFriend(id, username)
                    if (status == InvitationStatus.DECLINED || status == InvitationStatus.EXPIRED) failed += username
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    failed += username
                }
            }
            if (failed.isEmpty()) null else "Lobby created. Check invitations for ${failed.joinToString()}."
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            "Lobby created. Check its name and category before sending invitations."
        }
        goHome()
        navigate(Destination.Lobby(id))
        if (setupError != null) change { copy(error = setupError) }
    }

    fun renameGroup(name: String) = groupAction("Unable to rename the lobby.") { repository.renameGroup(it, name) }

    fun deleteGroup() = groupAction("Unable to cancel the lobby.") {
        repository.deleteGroup(it)
        goHome()
    }

    fun deleteListedGroup(id: String) = perform("Unable to delete the lobby. Try again.") {
        repository.deleteGroup(id)
    }

    fun inviteFriend(username: String) = groupAction("Unable to invite this friend.") {
        val status = repository.inviteFriend(it, username)
        if (state.value.sentError != null) {
            change { copy(message = "Invitation for $username — ${status.name.lowercase()}.") }
        }
    }

    fun updateFilters(filters: MovieFilters) = groupAction("Unable to update the category.") { repository.updateFilters(it, filters) }

    fun startSession() = groupAction("Unable to start voting. Check the lobby and selected category.") { repository.startSession(it) }

    fun startNextRound(filters: MovieFilters) = groupAction("No more films match this category. Try changing it.") { repository.startNextRound(it, filters) }

    fun submitSwipe(movieId: Long, choice: SwipeChoice) = groupAction("Your vote could not be saved. Try again.") { id ->
        val round = state.value.group?.round
        repository.submitSwipe(id, movieId, choice)
        change {
            if (group?.id == id && group.round == round) copy(votes = votes.orEmpty() + movieId) else this
        }
    }

    suspend fun monitorLobby(id: String) = lobbySync.monitor(id)

    fun refreshLobby() {
        val destination = state.value.destination as? Destination.Lobby ?: return
        if (!state.value.refreshingLobby) lobbySync.refresh(destination.id)
    }

    fun retryGroup() {
        val target = state.value.destination as? Destination.Lobby ?: return
        watchGroup(target.id)
    }

    fun retryAvailability() {
        val group = state.value.group ?: return
        if (group.status == GroupStatus.MATCHED) fetchAvailability(group.id)
    }

    private fun watchGroup(id: String) {
        val uid = state.value.session?.uid ?: return
        stopObservingGroup()
        change { copy(groupLoading = true, groupError = null, votesError = null) }
        groupJob = viewModelScope.launch {
            observe(repository.liveGroup(id), onError = { copy(groupError = it, groupLoading = false) }) { live ->
                lobbySync.onLive(id, live)
            }
        }
        sentJob = viewModelScope.launch {
            state.map { current ->
                val room = current.group
                room?.id == id && room.ownerUid == uid && room.status == GroupStatus.WAITING
            }.distinctUntilChanged().collectLatest { hosting ->
                if (!hosting) return@collectLatest
                observe(repository.sentInvitations(uid, id), onError = { copy(sentError = it) }) { invitations ->
                    change { withSentInvitations(invitations) }
                }
            }
        }
        votesJob = viewModelScope.launch {
            state.map { it.group?.takeIf { group -> group.id == id && group.status == GroupStatus.VOTING }?.round }
                .distinctUntilChanged().collect { round ->
                    observeVotes(id, uid, round)
                }
        }
    }

    private var voteListener: Job? = null

    private fun observeVotes(id: String, uid: String, round: Int?) {
        voteListener?.cancel()
        if (round == null) return
        voteListener = viewModelScope.launch {
            observe(repository.votes(id, uid, round), onError = { copy(votesError = it) }) { confirmed ->
                change {
                    if (group?.id == id && group.round == round && group.status == GroupStatus.VOTING) {
                        copy(votes = votes.orEmpty() + confirmed, votesError = null)
                    } else this
                }
            }
        }
    }

    private fun stopObservingGroup() {
        groupJob?.cancel()
        sentJob?.cancel()
        votesJob?.cancel()
        voteListener?.cancel()
        availabilityJob?.cancel()
    }

    private fun fetchAvailability(id: String) {
        if (availabilityJob?.isActive == true) return
        change { copy(availabilityLoading = true, availabilityError = null) }
        availabilityJob = viewModelScope.launch {
            try {
                val availability = repository.matchAvailability(id)
                change { copy(availability = availability) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                change { copy(availabilityError = error.userMessage("Streaming availability could not be loaded.")) }
            } finally {
                if ((state.value.destination as? Destination.Lobby)?.id == id) change { copy(availabilityLoading = false) }
            }
        }
    }

    private fun groupAction(fallback: String, action: suspend (String) -> Unit) {
        val group = state.value.group ?: return
        perform(fallback) {
            action(group.id)
            if (group.status != GroupStatus.VOTING && state.value.group == group) {
                lobbySync.refresh(group.id)
            }
        }
    }

    private fun perform(fallback: String, action: suspend () -> Unit) {
        if (state.value.busy) return
        change { copy(busy = true, error = null, message = null) }
        viewModelScope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                change { copy(error = error.userMessage(fallback)) }
            } finally {
                change { copy(busy = false) }
                openPendingInvitation()
            }
        }
    }

    private suspend fun <T> observe(flow: Flow<T>, onError: FlickUiState.(String) -> FlickUiState, onValue: (T) -> Unit) {
        flow.catch { error ->
            change { onError(error.userMessage("Unable to load data. Check your connection and try again.")) }
        }.collect { onValue(it) }
    }

    private fun change(update: FlickUiState.() -> FlickUiState) = mutableState.update(update)
}
