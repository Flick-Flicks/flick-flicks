package app.flickflicks.data

import android.content.Context
import app.flickflicks.BuildConfig
import app.flickflicks.model.CatalogOption
import app.flickflicks.model.CatalogOptions
import app.flickflicks.model.Connection
import app.flickflicks.model.Group
import app.flickflicks.model.Invitation
import app.flickflicks.model.InvitationStatus
import app.flickflicks.model.MatchAvailability
import app.flickflicks.model.MovieFilters
import app.flickflicks.model.Profile
import app.flickflicks.model.Session
import app.flickflicks.model.SwipeChoice
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

class FlickRepository private constructor(
    private val services: FirebaseServices,
    private val push: PushRegistration,
) {
    private val auth = services.auth
    private val profiles = services.firestore.collection("profiles")
    private val groups = services.firestore.collection("groups")
    private val invitations = services.firestore.collection("invitations")
    private val activeSession = MutableStateFlow(auth.currentUser.toSession())

    val pushEnabled = push.enabled
    val session = activeSession.asStateFlow()

    init {
        auth.addAuthStateListener { client ->
            activeSession.value = client.currentUser.toSession()
            push.onSessionChanged(client.currentUser?.uid)
        }
    }

    suspend fun signUp(username: String, email: String, password: String) {
        require(username.trim().matches(usernamePattern)) {
            "Use 3–24 letters, numbers or underscores, including at least one letter."
        }
        auth.createUserWithEmailAndPassword(email.trim(), password).await()
        createProfile(username)
    }

    suspend fun signIn(usernameOrEmail: String, password: String) {
        val identifier = usernameOrEmail.trim()
        if ('@' in identifier) {
            auth.signInWithEmailAndPassword(identifier, password).await()
        } else {
            val result = services.call("signInWithUsername", mapOf("username" to identifier, "password" to password))
            auth.signInWithCustomToken(result.getValue("token") as String).await()
        }
    }

    suspend fun resetPassword(email: String) {
        try {
            auth.sendPasswordResetEmail(email.trim()).await()
        } catch (_: FirebaseAuthInvalidUserException) {
            // Give the same recovery response for an address with no account.
        }
    }

    suspend fun createProfile(username: String) {
        services.call("createProfile", mapOf("username" to username.trim()))
    }

    suspend fun updateDisplayName(name: String) {
        val displayName = name.trim()
        require(displayName.length <= 40) { "Enter a display name with up to 40 characters." }
        val user = checkNotNull(auth.currentUser)
        val profile = UserProfileChangeRequest.Builder()
            .setDisplayName(displayName.takeIf(String::isNotEmpty))
            .build()
        user.updateProfile(profile).await()
        activeSession.value = auth.currentUser.toSession()
    }

    suspend fun signOut() = push.beforeSignOut()

    suspend fun deleteAccount(password: String) {
        val user = checkNotNull(auth.currentUser)
        val email = checkNotNull(user.email)
        user.reauthenticate(EmailAuthProvider.getCredential(email, password)).await()
        user.delete().await()
        push.forget(user.uid)
    }

    suspend fun setPushEnabled(enabled: Boolean) = push.setEnabled(enabled)
    suspend fun syncPushToken(token: String? = null) = push.sync(token)

    fun profile(uid: String): Flow<Profile?> = profiles.document(uid).observe { snapshot ->
        snapshot.getString("username")?.let(::Profile)
    }

    fun connections(uid: String, serverOnly: Boolean = false): Flow<List<Connection>> =
        profiles.document(uid).collection("connections").observe(serverOnly) { snapshot ->
            snapshot.documents.mapNotNull { it.data?.toConnection(it.id) }.sortedBy { it.username }
        }

    fun invitations(uid: String, serverOnly: Boolean = false): Flow<List<Invitation>> =
        invitations.whereEqualTo("recipientUid", uid).whereEqualTo("status", "PENDING").observe(serverOnly) { snapshot ->
            snapshot.documents.sortedByDescending { it.getTimestamp("createdAt") }
                .mapNotNull { it.toInvitation() }
        }

    fun sentInvitations(uid: String, groupId: String): Flow<Map<String, InvitationStatus>> =
        invitations.whereEqualTo("senderUid", uid).whereEqualTo("groupId", groupId).observe { snapshot ->
            buildMap {
                for (doc in snapshot.documents) {
                    val recipient = doc.getString("recipientUid") ?: continue
                    val status = InvitationStatus.entries.firstOrNull { it.name == doc.getString("status") } ?: continue
                    put(recipient, status)
                }
            }
        }

    fun groups(uid: String): Flow<List<Group>> =
        groups.whereArrayContains("members", uid).observe { snapshot ->
            snapshot.documents.sortedByDescending { it.getTimestamp("createdAt") }
                .mapNotNull { it.toGroup() }
        }

    fun group(groupId: String): Flow<Group?> = groups.document(groupId).observe { it.toGroup() }

    internal val isLocal get() = services.isLocal

    internal fun liveGroup(groupId: String): Flow<LiveGroup> =
        groups.document(groupId).observe(MetadataChanges.INCLUDE) {
            LiveGroup(it.toGroup(), it.metadata.isFromCache)
        }

    internal suspend fun lobbyState(groupId: String, knownRevision: Long?): LobbySnapshot {
        val payload = buildMap<String, Any> {
            put("groupId", groupId)
            if (knownRevision != null) put("knownRevision", knownRevision)
        }
        val result = services.call("getLobbyState", payload, timeoutSeconds = 6)
        return result.toLobbySnapshot(groupId, knownRevision)
    }

    fun votes(groupId: String, uid: String, round: Int): Flow<Set<Long>> {
        val group = groups.document(groupId)
        val bucket = if (round == 2) group.collection("rounds").document("2") else group
        return bucket.collection("votes").document(uid).observe { snapshot ->
            val choices = snapshot.get("choices") as? Map<*, *>
            choices?.keys?.mapNotNull { it.toString().toLongOrNull() }?.toSet().orEmpty()
        }
    }

    suspend fun respondToFriend(username: String, accept: Boolean) {
        services.call("respondToFriendRequest", mapOf("username" to username, "accept" to accept))
    }

    suspend fun searchUser(username: String): Connection =
        services.call("searchUser", mapOf("username" to username.trim())).toConnection()

    suspend fun setFollow(username: String, following: Boolean): Connection =
        services.call("setFollow", mapOf("username" to username, "following" to following)).toConnection()

    suspend fun getCatalogOptions(region: String): CatalogOptions {
        val response = services.call("getCatalogOptions", mapOf("region" to region, "language" to "en-US"))
        return CatalogOptions(
            region = response.getValue("region") as String,
            genres = response.catalogOptions("genres"),
            providers = response.catalogOptions("providers"),
        )
    }

    private fun Map<*, *>.catalogOptions(key: String): List<CatalogOption> =
        (getValue(key) as List<*>).map { value ->
            val option = value as Map<*, *>
            CatalogOption((option.getValue("id") as Number).toInt(), option.getValue("name") as String)
        }

    suspend fun createGroup(name: String, requestId: String, filters: MovieFilters = MovieFilters()): String =
        services.call("createGroup", mapOf("name" to name, "requestId" to requestId, "filters" to filters.toPayload()))
            .getValue("groupId") as String

    suspend fun renameGroup(groupId: String, name: String) {
        groupAction("renameGroup", groupId, mapOf("name" to name))
    }

    suspend fun deleteGroup(groupId: String) {
        groupAction("deleteGroup", groupId)
    }

    suspend fun inviteFriend(groupId: String, username: String): InvitationStatus =
        InvitationStatus.valueOf(groupAction("inviteFriend", groupId, mapOf("username" to username)).string("status"))

    suspend fun respondToInvitation(invitationId: String, accept: Boolean): String =
        services.call("respondToInvitation", mapOf("invitationId" to invitationId, "accept" to accept))
            .getValue("groupId") as String

    suspend fun updateFilters(groupId: String, filters: MovieFilters) {
        groupAction("updateGroupFilters", groupId, mapOf("filters" to filters.toPayload()))
    }

    suspend fun startSession(groupId: String) {
        groupAction("startSession", groupId)
    }

    suspend fun startNextRound(groupId: String, filters: MovieFilters? = null) {
        val fields = filters?.let { mapOf("filters" to it.toPayload()) }.orEmpty()
        groupAction("startNextRound", groupId, fields)
    }

    suspend fun submitSwipe(groupId: String, movieId: Long, choice: SwipeChoice) {
        groupAction("submitSwipe", groupId, mapOf("movieId" to movieId, "choice" to choice.wireValue))
    }

    suspend fun matchAvailability(groupId: String): MatchAvailability {
        val response = groupAction("getMatchAvailability", groupId)
        return MatchAvailability(
            movieId = (response.getValue("movieId") as Number).toLong(),
            region = response.string("region"),
            providers = response.toWatchProviders(),
            link = response["link"] as? String,
            attribution = response["attribution"] as? String,
        )
    }

    private suspend fun groupAction(
        name: String,
        groupId: String,
        fields: Map<String, Any> = emptyMap(),
    ): Map<*, *> = services.call(name, fields + ("groupId" to groupId))

    private fun Map<*, *>.getValue(key: String): Any = checkNotNull(this[key])

    private fun FirebaseUser?.toSession(): Session? = this?.let { Session(it.uid, it.email, it.displayName) }

    companion object {
        private val usernamePattern = Regex("(?=.*[a-zA-Z])[a-zA-Z0-9_]{3,24}")
        private var instance: FlickRepository? = null

        @Synchronized
        fun create(context: Context): FlickRepository = instance ?: context.applicationContext.let { appContext ->
            val client = if (BuildConfig.DEBUG) {
                localClient(appContext, FirebaseServices.EMULATOR_APP)
            } else {
                val app = checkNotNull(FirebaseApp.initializeApp(appContext)) {
                    "Missing Firebase configuration for the release build."
                }
                configuredClient(appContext, app, null)
            }
            client.also { instance = it }
        }

        internal fun localClient(context: Context, clientName: String, host: String = FirebaseServices.EMULATOR_HOST): FlickRepository =
            configuredClient(context, FirebaseServices.localApp(context, clientName), host)

        private fun configuredClient(context: Context, app: FirebaseApp, emulatorHost: String?): FlickRepository {
            val services = FirebaseServices(app, emulatorHost)
            services.auth.setLanguageCode("en")
            val preferences = context.getSharedPreferences("push-${app.name}", Context.MODE_PRIVATE)
            val push = PushRegistration(services, preferences, emulatorHost != null)
            push.onSessionChanged(services.auth.currentUser?.uid)
            return FlickRepository(services, push)
        }
    }
}
