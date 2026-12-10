package app.flickflicks.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.flickflicks.data.CatalogOption
import app.flickflicks.data.Connection
import app.flickflicks.data.FlickRepository
import app.flickflicks.data.Invitation
import app.flickflicks.data.Night
import app.flickflicks.data.ProfileState
import app.flickflicks.data.userMessage
import app.flickflicks.push.Push
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctionsException.Code
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Welcome : Screen
    data object SignIn : Screen
    data object SignUp : Screen
    data object Landing : Screen
    data object CreateNight : Screen
    data object Friends : Screen
    data class Invitations(val focusId: String? = null) : Screen
    data class Night(val id: String) : Screen
    data object Settings : Screen
}

/** Session state shared by every screen: account, navigation, real-time data and the busy flag. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {
    val repo = FlickRepository.get(app)
    private val context get() = getApplication<Application>()

    private val uidFlow = MutableStateFlow(repo.currentUid)
    val uid: StateFlow<String?> = uidFlow

    val backstack = mutableStateListOf<Screen>(if (repo.currentUid == null) Screen.Welcome else Screen.Landing)
    val screen get() = backstack.last()

    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
    /** Username typed during sign-up, kept while the profile is being created. */
    var pendingUsername by mutableStateOf<String?>(null)
        private set
    var genres by mutableStateOf<List<CatalogOption>>(emptyList())
        private set
    private var pendingInvitation: String? = null
    /** Usernames invited per night during this session: the host cannot read invitations back from Firestore. */
    val invitedByNight = mutableStateMapOf<String, Set<String>>()
    fun markInvited(nightId: String, username: String) {
        invitedByNight[nightId] = invitedByNight[nightId].orEmpty() + username
    }

    val profile: StateFlow<ProfileState> = perUser(ProfileState.Loading) { repo.profile(it) }
    val nights: StateFlow<List<Night>> = perUser(emptyList()) { repo.myNights(it) }
    val invitations: StateFlow<List<Invitation>> = perUser(emptyList()) { repo.pendingInvitations(it) }
    val connections: StateFlow<List<Connection>> = perUser(emptyList()) { repo.connections(it) }

    private val authListener = FirebaseAuth.AuthStateListener { auth ->
        val now = auth.currentUser?.uid
        if (now == uidFlow.value) return@AuthStateListener
        uidFlow.value = now
        backstack.clear()
        if (now == null) {
            backstack += Screen.Welcome
            genres = emptyList()
        } else {
            backstack += Screen.Landing
            pendingInvitation?.let { backstack += Screen.Invitations(it); pendingInvitation = null }
            onSignedIn()
        }
    }

    init {
        repo.auth.addAuthStateListener(authListener)
        if (repo.currentUid != null) onSignedIn()
    }

    override fun onCleared() = repo.auth.removeAuthStateListener(authListener)

    private fun <T> perUser(initial: T, source: (String) -> Flow<T>): StateFlow<T> =
        uidFlow.flatMapLatest { uid ->
            if (uid == null) flowOf(initial)
            else source(uid).catch { error ->
                // A listener closes when the account signs out: only report errors of the current session.
                if (repo.currentUid == uid) message = error.userMessage()
                emit(initial)
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, initial)

    private fun onSignedIn() {
        loadGenres()
        if (repo.isProduction && Push.isEnabled(context) && Push.hasPermission(context))
            viewModelScope.launch { runCatching { Push.register(context, repo) } }
    }

    fun loadGenres() {
        if (genres.isNotEmpty() || repo.currentUid == null) return
        viewModelScope.launch { runCatching { repo.catalogOptions() }.onSuccess { genres = it.genres } }
    }

    // ---------- Navigation ----------
    fun navigate(to: Screen) { backstack += to }
    fun replace(to: Screen) { backstack[backstack.lastIndex] = to }
    fun back(): Boolean {
        if (backstack.size <= 1) return false
        backstack.removeAt(backstack.lastIndex)
        return true
    }

    /** Opens an invitation from a notification, now or right after sign-in. */
    fun openInvitation(invitationId: String) {
        if (repo.currentUid == null) pendingInvitation = invitationId
        else navigate(Screen.Invitations(invitationId.ifBlank { null }))
    }

    // ---------- Actions ----------
    /** Runs one server action at a time and turns its failure into a message. */
    fun run(overrides: Map<Code, String> = emptyMap(), action: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = null
        viewModelScope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { message = e.userMessage(overrides) }
            finally { busy = false }
        }
    }

    fun signIn(email: String, password: String) = run { repo.signIn(email, password) }

    fun signUp(username: String, email: String, password: String) {
        pendingUsername = username
        run(mapOf(Code.ALREADY_EXISTS to "This username is taken. Choose another one.")) {
            repo.register(email, password)
            repo.createProfile(username)
            pendingUsername = null
        }
    }

    fun chooseUsername(username: String) = run(mapOf(
        Code.ALREADY_EXISTS to "This username is taken. Choose another one.",
        Code.INVALID_ARGUMENT to "Use 3 to 24 letters, digits or underscores.",
    )) {
        pendingUsername = username
        repo.createProfile(username)
        pendingUsername = null
    }

    fun resetPassword(email: String) = run {
        repo.sendPasswordReset(email)
        message = "We sent a reset link to $email."
    }

    fun signOut() = run {
        runCatching { Push.unregister(context, repo, remember = false) }
        repo.signOut()
    }

    fun deleteAccount() = run {
        runCatching { Push.unregister(context, repo, remember = false) }
        repo.deleteAccount()
    }

    fun setPush(enabled: Boolean, onNeedsPermission: () -> Unit) {
        if (!repo.isProduction) {
            message = "Notifications work with the production Firebase project, not with the local emulators."
            return
        }
        if (enabled && !Push.hasPermission(context)) { onNeedsPermission(); return }
        run { if (enabled) Push.register(context, repo) else Push.unregister(context, repo) }
    }

    fun follow(username: String, following: Boolean, after: () -> Unit = {}) = run(mapOf(
        Code.NOT_FOUND to "Nobody uses the username \"$username\".",
        Code.INVALID_ARGUMENT to "You cannot follow yourself.",
    )) {
        repo.setFollow(username, following)
        after()
    }

    fun respond(invitation: Invitation, accept: Boolean) = run(mapOf(
        Code.FAILED_PRECONDITION to "This movie night has already started or you are no longer friends.",
        Code.PERMISSION_DENIED to "This invitation is not yours.",
    )) {
        val groupId = repo.respond(invitation.id, accept)
        if (accept) {
            backstack.removeAll { it is Screen.Invitations }
            navigate(Screen.Night(groupId))
        }
    }
}
