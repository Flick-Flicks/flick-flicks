package app.flickflicks.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.flickflicks.R
import app.flickflicks.model.GroupStatus
import app.flickflicks.ui.auth.ProfileCompletionScreen
import app.flickflicks.ui.auth.SignInScreen
import app.flickflicks.ui.auth.SignUpScreen
import app.flickflicks.ui.auth.WelcomeScreen
import app.flickflicks.ui.components.FilmBackButton
import app.flickflicks.ui.components.FilmButton
import app.flickflicks.ui.lobby.BannerNotice
import app.flickflicks.ui.lobby.FriendsDialog
import app.flickflicks.ui.lobby.GroupCreationScreen
import app.flickflicks.ui.lobby.InvitationBannerHost
import app.flickflicks.ui.lobby.InvitationInboxScreen
import app.flickflicks.ui.lobby.InvitationScreen
import app.flickflicks.ui.lobby.LandingScreen
import app.flickflicks.ui.lobby.LobbyCatalog
import app.flickflicks.ui.lobby.MatchScreen
import app.flickflicks.ui.lobby.NoMatchScreen
import app.flickflicks.ui.lobby.WaitingLobbyScreen
import app.flickflicks.ui.settings.SettingsScreen
import app.flickflicks.ui.swipe.SwipeScreen
import app.flickflicks.ui.theme.FlickColors

@Composable
internal fun FlickApp(
    state: FlickUiState,
    actions: FlickViewModel,
    onContact: () -> Unit,
    onNotificationsChange: (Boolean) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        FlickContent(state, actions, onContact, onNotificationsChange)
        key(state.session?.uid) {
            val invitation = state.bannerInvitation
            val friend = state.bannerFriend
            val notice = when {
                friend != null -> BannerNotice("friend:" + friend.username, stringResource(R.string.friends_requests),
                    stringResource(R.string.friends_request_from, friend.username))
                invitation != null -> BannerNotice(invitation.id, invitation.groupName,
                    stringResource(R.string.lobby_invitation_sender, invitation.senderUsername))
                else -> null
            }
            InvitationBannerHost(
                notice, state.busy,
                if (friend != null) state.error else state.invitationResponseError?.takeIf { it.invitationId == invitation?.id }?.message,
                { id, accept ->
                    if (id.startsWith("friend:")) actions.respondToFriend(id.removePrefix("friend:"), accept)
                    else actions.respondToInvitation(id, accept)
                }, actions::dismissInvitationBanner,
            )
        }
    }
}

@Composable
private fun FlickContent(
    state: FlickUiState,
    actions: FlickViewModel,
    onContact: () -> Unit,
    onNotificationsChange: (Boolean) -> Unit,
) {
    val destination = state.destination
    val session = state.session
    var selectedFriends by rememberSaveable(session?.uid) { mutableStateOf(listOf<String>()) }
    val catalog = LobbyCatalog(state.catalogOptions, state.catalogLoading, state.catalogError, actions::loadCatalog, actions::retryCatalog)
    val completingProfile = session != null && state.profile == null && !state.profileLoading && state.profileError == null
    BackHandler(enabled = state.busy || completingProfile || state.friendDialog || destination !in listOf(Destination.Home, Destination.Welcome)) {
        if (completingProfile && !state.busy) actions.signOut() else actions.back()
    }
    SceneEntrance(destination) {
        when {
            state.sessionLoading || (state.profileLoading && !state.busy) -> LoadingPage()
            state.profileError != null -> LoadingPage(state.profileError, actions::retryAccount, actions::signOut)
            session == null || (state.profile == null && state.busy && destination in listOf(Destination.SignIn, Destination.SignUp)) -> {
                Authentication(state, actions)
            }
            state.profile == null -> ProfileCompletionScreen(actions::signOut, actions::completeProfile, state.busy, state.error)
            else -> when (destination) {
                Destination.Welcome, Destination.SignUp, Destination.SignIn, Destination.Home -> LandingScreen(
                    groups = state.groups,
                    ownerUid = session.uid,
                    busy = state.busy,
                    actionError = state.error,
                    onDeleteGroup = actions::deleteListedGroup,
                    pendingInvitations = state.invitations.size,
                    onCreate = { selectedFriends = emptyList(); actions.open(Destination.CreateGroup) },
                    onJoin = { actions.open(Destination.Inbox) },
                    onFindFriends = actions::openFriendSearch,
                    requests = state.followRequests,
                    username = state.profile.username,
                    onSettings = { actions.open(Destination.Settings) },
                    onOpenGroup = { actions.open(Destination.Lobby(it)) },
                    groupsError = state.groupsError,
                    onRetry = actions::retryAccount,
                )
                Destination.Settings -> SettingsScreen(
                    username = state.profile.username,
                    notificationsEnabled = state.notificationsEnabled,
                    onBack = actions::back,
                    onNotificationsChange = onNotificationsChange,
                    onContact = onContact,
                    onFriends = actions::openFriendSearch,
                    onLogout = actions::signOut,
                    onDeleteAccount = actions::deleteAccount,
                    busy = state.busy,
                    error = state.error,
                    email = session.email,
                    displayName = session.displayName,
                    onEditDisplayName = actions::updateDisplayName,
                )
                Destination.CreateGroup -> GroupCreationScreen(
                    friends = state.connections,
                    selectedFriends = selectedFriends,
                    onSelectionChange = { selectedFriends = it },
                    catalog = catalog,
                    busy = state.busy,
                    error = state.error.takeUnless { state.friendDialog } ?: state.connectionsError,
                    onBack = actions::back,
                    onFindFriends = actions::openFriendSearch,
                    onCreate = actions::createGroup,
                )
                Destination.Inbox -> when {
                    state.invitationsLoading -> LoadingPage(onBack = actions::back)
                    state.invitationsError != null -> LoadingPage(state.invitationsError, actions::retryAccount, actions::back)
                    else -> InvitationInboxScreen(
                        invitations = state.invitations, busy = state.busy,
                        error = state.invitationResponseError?.message ?: state.error, onBack = actions::back,
                        onFindFriends = actions::openFriendSearch,
                        onOpenInvitation = { actions.open(Destination.InvitationDetails(it)) },
                        onDecline = { actions.respondToInvitation(it, false) },
                    )
                }
                is Destination.InvitationDetails -> {
                    val invitation = state.invitation
                    if (invitation != null) InvitationScreen(
                        invitation, state.busy,
                        state.invitationResponseError?.takeIf { it.invitationId == invitation.id }?.message ?: state.error,
                        actions::back,
                        onJoin = { actions.respondToInvitation(invitation.id, true) },
                        onDecline = { actions.respondToInvitation(invitation.id, false) },
                    ) else if (state.busy) LoadingPage(onBack = actions::back)
                    else LoadingPage(stringResource(R.string.invitation_unavailable), onBack = actions::back)
                }
                is Destination.Lobby -> {
                    val lifecycle = LocalLifecycleOwner.current.lifecycle
                    LaunchedEffect(lifecycle, destination.id, session.uid) {
                        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { actions.monitorLobby(destination.id) }
                    }
                    LobbyDestination(state, actions, session.uid, catalog)
                }
            }
        }
    }
    if (state.friendDialog) {
        FriendsDialog(
            result = state.searchResult, connections = state.connections, busy = state.busy,
            error = state.error ?: state.connectionsError, onDismiss = actions::closeFriendSearch,
            onSearch = actions::searchUser, onSetFollow = actions::setFollow, onRespond = actions::respondToFriend,
            onChooseFriend = when (destination) {
                Destination.Home, Destination.Welcome, Destination.SignIn, Destination.SignUp, Destination.Settings -> { name ->
                    selectedFriends = listOf(name)
                    actions.open(Destination.CreateGroup)
                }
                Destination.CreateGroup -> { name ->
                    selectedFriends = (selectedFriends + name).distinct()
                    actions.closeFriendSearch()
                }
                else -> null
            },
        )
    }
}

@Composable
private fun Authentication(state: FlickUiState, actions: FlickViewModel) {
    when (state.destination) {
        Destination.SignIn -> SignInScreen(actions::back, actions::signIn, actions::resetPassword, state.busy, state.error, state.message)
        Destination.SignUp -> SignUpScreen(actions::back, actions::signUp, state.busy, state.error)
        else -> WelcomeScreen(
            onSignIn = { actions.open(Destination.SignIn) },
            onSignUp = { actions.open(Destination.SignUp) },
        )
    }
}

@Composable
private fun LobbyDestination(state: FlickUiState, actions: FlickViewModel, uid: String, catalog: LobbyCatalog) {
    val group = state.group
    when {
        state.groupLoading && state.syncDelayed -> LoadingPage(
            stringResource(R.string.lobby_sync_delayed), if (state.refreshingLobby) null else actions::refreshLobby, actions::back,
        )
        state.groupLoading -> LoadingPage(onBack = actions::back)
        state.groupError != null || state.votesError != null -> LoadingPage(
            state.groupError ?: state.votesError, actions::retryGroup, actions::back,
        )
        group == null -> LoadingPage(stringResource(R.string.lobby_unavailable), onBack = actions::back)
        else -> when (group.status) {
            GroupStatus.WAITING -> WaitingLobbyScreen(
                group = group, catalog = catalog, uid = uid, username = state.profile?.username.orEmpty(),
                connections = state.connections, sent = state.sentInvitations, busy = state.busy,
                error = state.error.takeUnless { state.friendDialog } ?: state.connectionsError ?: state.sentError,
                onBack = actions::back,
                onRefresh = actions::refreshLobby, refreshing = state.refreshingLobby, delayed = state.syncDelayed,
                onStart = actions::startSession, onRename = actions::renameGroup, onDelete = actions::deleteGroup,
                onInvite = actions::inviteFriend, onUpdateFilters = actions::updateFilters, onFindFriends = actions::openFriendSearch,
                message = state.message,
            )
            GroupStatus.VOTING -> key(group.id, group.round, uid) {
                val movies = remember(group.movies, group.members) { group.votingOrder(uid) }
                SwipeScreen(
                    movies = movies, votes = state.votes, busy = state.busy, error = state.error,
                    onBack = actions::back, onVote = actions::submitSwipe, round = group.round,
                    totalVotes = group.totalVotes, memberCount = group.members.size,
                    onSyncRetry = if (state.syncDelayed) actions::refreshLobby else null,
                )
            }
            GroupStatus.FINISHED_NO_MATCH -> NoMatchScreen(
                group, catalog, uid, state.busy, state.error, actions::back, actions::startNextRound,
                onSyncRetry = if (state.syncDelayed) actions::refreshLobby else null,
            )
            GroupStatus.MATCHED -> {
                LaunchedEffect(group.id) {
                    if (state.availability == null && state.availabilityError == null) actions.retryAvailability()
                }
                MatchScreen(group, state.availability, state.availabilityLoading, state.availabilityError, actions::back, actions::retryAvailability)
            }
        }
    }
}

@Composable
private fun LoadingPage(error: String? = null, onRetry: (() -> Unit)? = null, onBack: (() -> Unit)? = null) {
    Box(Modifier.fillMaxSize().background(FlickColors.Cream).safeDrawingPadding()) {
        if (onBack != null) FilmBackButton(onBack, Modifier.align(Alignment.TopStart).padding(8.dp))
        Column(
            Modifier.align(Alignment.Center).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (error == null) {
                if (onBack == null) Image(painterResource(R.drawable.logo_film), null, Modifier.size(104.dp))
                val label = stringResource(R.string.loading)
                CircularProgressIndicator(Modifier.semantics { contentDescription = label })
            } else {
                Text(error, color = FlickColors.Ink, textAlign = TextAlign.Center)
            }
            if (onRetry != null) FilmButton(stringResource(R.string.retry), onRetry)
        }
    }
}
