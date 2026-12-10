package app.flickflicks.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Every read and write the app makes. Writes go through the callable Cloud Functions documented in
 * back/README.md; reads are real-time Firestore listeners allowed by back/firestore.rules.
 */
class FlickRepository(
    val auth: FirebaseAuth,
    private val db: FirebaseFirestore,
    private val functions: FirebaseFunctions,
    /** True when the app talks to the production project, which is the only one that can deliver push notifications. */
    val isProduction: Boolean,
) {
    val currentUid get() = auth.currentUser?.uid
    val currentEmail get() = auth.currentUser?.email

    // ---------- Account ----------
    suspend fun register(email: String, password: String) { auth.createUserWithEmailAndPassword(email.trim(), password).await() }
    suspend fun signIn(email: String, password: String) { auth.signInWithEmailAndPassword(email.trim(), password).await() }
    suspend fun sendPasswordReset(email: String) { auth.sendPasswordResetEmail(email.trim()).await() }
    fun signOut() = auth.signOut()
    suspend fun deleteAccount() { auth.currentUser?.delete()?.await() }

    /** Reserves the username and returns its canonical (lower-case) form. */
    suspend fun createProfile(username: String): String =
        call("createProfile", mapOf("username" to username.trim()))["username"] as? String ?: username.trim().lowercase()

    fun profile(uid: String): Flow<ProfileState> = observe(db.collection("profiles").document(uid)) { snap ->
        snap.getString("username")?.let { ProfileState.Ready(it) } ?: ProfileState.Missing
    }

    // ---------- Friends ----------
    suspend fun searchUser(username: String): SearchResult {
        val r = call("searchUser", mapOf("username" to username.trim()))
        return SearchResult(r["username"] as? String ?: username, r["isSelf"] == true, r["following"] == true, r["followsYou"] == true)
    }

    suspend fun setFollow(username: String, following: Boolean) {
        call("setFollow", mapOf("username" to username, "following" to following))
    }

    fun connections(uid: String): Flow<List<Connection>> =
        observeQuery(db.collection("profiles").document(uid).collection("connections")) { docs ->
            docs.map {
                Connection(it.id, it.getString("username").orEmpty(), it.getBoolean("following") == true, it.getBoolean("followsYou") == true)
            }.sortedBy { it.username }
        }

    // ---------- Movie nights ----------
    suspend fun createNight(name: String, requestId: String = UUID.randomUUID().toString()): String =
        call("createGroup", mapOf("name" to name.trim(), "requestId" to requestId))["groupId"] as String

    suspend fun renameNight(groupId: String, name: String) { call("renameGroup", mapOf("groupId" to groupId, "name" to name.trim())) }
    suspend fun deleteNight(groupId: String) { call("deleteGroup", mapOf("groupId" to groupId)) }
    suspend fun updateFilters(groupId: String, filters: Filters) {
        call("updateGroupFilters", mapOf("groupId" to groupId, "filters" to filters.toPayload()))
    }
    suspend fun startVoting(groupId: String) { call("startSession", mapOf("groupId" to groupId)) }
    suspend fun startNextRound(groupId: String, filters: Filters?) {
        call("startNextRound", buildMap {
            put("groupId", groupId)
            filters?.let { put("filters", it.toPayload()) }
        })
    }
    suspend fun vote(groupId: String, movieId: Long, like: Boolean) {
        call("submitSwipe", mapOf("groupId" to groupId, "movieId" to movieId, "choice" to if (like) "like" else "pass"))
    }

    suspend fun catalogOptions(region: String = "FR"): CatalogOptions {
        val r = call("getCatalogOptions", mapOf("region" to region))
        fun options(key: String) = (r[key] as? List<*>).orEmpty().mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            CatalogOption((m["id"] as? Number)?.toLong() ?: return@mapNotNull null, m["name"] as? String ?: "")
        }
        return CatalogOptions(r["region"] as? String ?: region, options("genres"), options("providers"))
    }

    suspend fun availability(groupId: String): Availability {
        val r = call("getMatchAvailability", mapOf("groupId" to groupId))
        val providers = (r["providers"] as? List<*>).orEmpty().mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            Provider((m["id"] as? Number)?.toLong() ?: 0, m["name"] as? String ?: return@mapNotNull null, m["type"] as? String ?: "")
        }
        return Availability(r["region"] as? String ?: "", providers, r["link"] as? String, r["attribution"] as? String)
    }

    fun myNights(uid: String): Flow<List<Night>> =
        observeQuery(db.collection("groups").whereArrayContains("members", uid)) { docs ->
            docs.mapNotNull { it.toNight() }.sortedByDescending { it.createdAtMillis }
        }

    fun night(groupId: String): Flow<Night?> = observe(db.collection("groups").document(groupId)) { it.toNight() }

    /** Ids of the movies this user already voted on in the current round. */
    fun myVotes(groupId: String, uid: String, round: Int): Flow<Set<Long>> {
        val group = db.collection("groups").document(groupId)
        val ref = if (round >= 2) group.collection("rounds").document("2").collection("votes").document(uid)
        else group.collection("votes").document(uid)
        return observe(ref) { snap ->
            (snap.get("choices") as? Map<*, *>)?.keys?.mapNotNull { it.toString().toLongOrNull() }?.toSet().orEmpty()
        }
    }

    // ---------- Invitations ----------
    suspend fun invite(groupId: String, username: String): String =
        call("inviteFriend", mapOf("groupId" to groupId, "username" to username))["status"] as? String ?: "PENDING"

    suspend fun respond(invitationId: String, accept: Boolean): String =
        call("respondToInvitation", mapOf("invitationId" to invitationId, "accept" to accept))["groupId"] as String

    fun pendingInvitations(uid: String): Flow<List<Invitation>> =
        observeQuery(db.collection("invitations").whereEqualTo("recipientUid", uid)) { docs ->
            docs.map {
                Invitation(it.id, it.getString("groupId").orEmpty(), it.getString("groupName").orEmpty(),
                    it.getString("senderUsername").orEmpty(), it.getString("status").orEmpty(),
                    it.getTimestamp("createdAt")?.toDate()?.time ?: 0L)
            }.filter { it.status == "PENDING" }.sortedByDescending { it.createdAtMillis }
        }

    // ---------- Push ----------
    suspend fun setPushDevice(token: String, enabled: Boolean) {
        call("setPushDevice", mapOf("token" to token, "enabled" to enabled))
    }

    // ---------- Plumbing ----------
    private suspend fun call(name: String, data: Map<String, Any>): Map<*, *> =
        functions.getHttpsCallable(name).call(data).await().data as? Map<*, *> ?: emptyMap<String, Any>()

    private fun <T> observe(ref: DocumentReference, decode: (DocumentSnapshot) -> T): Flow<T> = callbackFlow {
        val sub = ref.addSnapshotListener { snap, error ->
            if (error != null) close(error) else if (snap != null) trySend(decode(snap))
        }
        awaitClose { sub.remove() }
    }

    private fun <T> observeQuery(query: Query, decode: (List<DocumentSnapshot>) -> T): Flow<T> = callbackFlow {
        val sub = query.addSnapshotListener { snap, error ->
            if (error != null) close(error) else if (snap != null) trySend(decode(snap.documents))
        }
        awaitClose { sub.remove() }
    }

    private fun DocumentSnapshot.toNight(): Night? {
        if (!exists()) return null
        val movies = (get("movies") as? List<*>).orEmpty().mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            Movie((m["movieId"] as? Number)?.toLong() ?: return@mapNotNull null, m["title"] as? String ?: "",
                m["overview"] as? String ?: "", m["posterPath"] as? String)
        }
        val f = get("filters") as? Map<*, *>
        fun ids(key: String) = (f?.get(key) as? List<*>).orEmpty().mapNotNull { (it as? Number)?.toLong() }
        val filters = Filters(
            genres = ids("genres"), maxMinutes = (f?.get("maxMinutes") as? Number)?.toLong(),
            yearFrom = (f?.get("yearFrom") as? Number)?.toLong(), originalLanguage = f?.get("originalLanguage") as? String,
            minRating = (f?.get("minRating") as? Number)?.toDouble(), region = f?.get("region") as? String ?: "FR",
            providers = ids("providers"),
        )
        return Night(
            id = id, name = getString("name").orEmpty(), ownerUid = getString("ownerUid").orEmpty(),
            members = (get("members") as? List<*>).orEmpty().filterIsInstance<String>(),
            status = NightStatus.of(getString("status")), movies = movies,
            matchedMovieId = getLong("matchedMovieId"), totalVotes = getLong("totalVotes") ?: 0,
            round = getLong("round")?.toInt() ?: 1, filters = filters,
            createdAtMillis = getTimestamp("createdAt")?.toDate()?.time ?: 0L,
        )
    }

    companion object {
        /** Address of the development machine as seen from the Android emulator. */
        const val EMULATOR_HOST = "10.0.2.2"

        @Volatile private var instance: FlickRepository? = null

        /**
         * Uses the production Firebase project when the build ships a google-services configuration
         * (Firebase then creates the default app at start-up). Otherwise it talks to the local emulators.
         */
        fun get(context: Context): FlickRepository = instance ?: synchronized(this) {
            instance ?: run {
                val default = FirebaseApp.getApps(context).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
                if (default != null) FlickRepository(FirebaseAuth.getInstance(default), FirebaseFirestore.getInstance(default),
                    FirebaseFunctions.getInstance(default, "us-central1"), isProduction = true)
                else localClient(context, "flick-local")
            }.also { instance = it }
        }

        /** A client of the Firebase Emulator Suite started with `npm start` in back/. */
        fun localClient(context: Context, clientName: String): FlickRepository {
            val options = FirebaseOptions.Builder().setProjectId("demo-flick-flicks")
                .setApplicationId("1:1234567890:android:aaaaaaaaaaaaaaaa")
                .setApiKey("A" + "a".repeat(38)).build()
            val app = FirebaseApp.initializeApp(context.applicationContext, options, clientName)
            val auth = FirebaseAuth.getInstance(app).apply { useEmulator(EMULATOR_HOST, 9099) }
            val db = FirebaseFirestore.getInstance(app).apply {
                firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build()
                useEmulator(EMULATOR_HOST, 8181)
            }
            val fn = FirebaseFunctions.getInstance(app, "us-central1").apply { useEmulator(EMULATOR_HOST, 5001) }
            return FlickRepository(auth, db, fn, isProduction = false)
        }
    }
}
