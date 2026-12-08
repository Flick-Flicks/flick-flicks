package app.flickflicks.demo

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class Movie(val movieId: Long = 0, val title: String = "", val overview: String = "", val posterPath: String? = null)
data class Group(
    val name: String = "", val ownerUid: String = "", val members: List<String> = emptyList(),
    val inviteCode: String = "", val status: String = "", val movies: List<Movie> = emptyList(),
    val matchedMovieId: Long? = null, val totalVotes: Long = 0
)
data class Lobby(val id: String, val name: String)

class FlickRepository(val auth: FirebaseAuth, private val db: FirebaseFirestore, private val functions: FirebaseFunctions) {
    suspend fun register(email: String, password: String) = auth.createUserWithEmailAndPassword(email.trim(), password).await()
    suspend fun login(email: String, password: String) = auth.signInWithEmailAndPassword(email.trim(), password).await()
    fun logout() = auth.signOut()

    private suspend fun call(name: String, data: Map<String, Any>): Map<*, *> =
        functions.getHttpsCallable(name).call(data).await().data as Map<*, *>

    suspend fun create(name: String, requestId: String = UUID.randomUUID().toString()) =
        call("createGroup", mapOf("name" to name, "requestId" to requestId)).getValueAsString("groupId")
    suspend fun join(code: String) = call("joinGroup", mapOf("inviteCode" to code)).getValueAsString("groupId")
    suspend fun rename(id: String, name: String) = call("renameGroup", mapOf("groupId" to id, "name" to name))
    suspend fun delete(id: String) = call("deleteGroup", mapOf("groupId" to id))
    suspend fun start(id: String) = call("startSession", mapOf("groupId" to id))
    suspend fun vote(id: String, film: Long, choice: String) =
        call("submitSwipe", mapOf("groupId" to id, "movieId" to film, "choice" to choice))

    fun myGroups(uid: String) = callbackFlow {
        val listener = db.collection("groups").whereArrayContains("members", uid).addSnapshotListener { snap, error ->
            if (error != null) close(error)
            else if (snap != null) trySend(snap.documents.map { Lobby(it.id, it.getString("name").orEmpty()) })
        }
        awaitClose { listener.remove() }
    }
    fun group(id: String) = observeDocument(db.collection("groups").document(id)) { it.toObject(Group::class.java) }
    fun myVotes(id: String, uid: String) = observeDocument(db.collection("groups").document(id).collection("votes").document(uid)) {
        (it.get("choices") as? Map<*, *>)?.keys?.mapNotNull { key -> key.toString().toLongOrNull() }?.toSet().orEmpty()
    }
    private fun <T> observeDocument(ref: com.google.firebase.firestore.DocumentReference, decode: (DocumentSnapshot) -> T) = callbackFlow {
        val sub = ref.addSnapshotListener { snap, error ->
            if (error != null) close(error)
            else if (snap != null) trySend(decode(snap))
        }
        awaitClose { sub.remove() }
    }
    private fun Map<*, *>.getValueAsString(key: String) = this[key] as String

    companion object {
        // In the team's production app, use its configured FirebaseApp with the public constructor.
        @Synchronized fun demo(context: Context): FlickRepository {
            cached?.let { return it }
            return localClient(context, "flick-local").also { cached = it }
        }
        internal fun localClient(context: Context, clientName: String): FlickRepository {
            val options = FirebaseOptions.Builder().setProjectId("demo-flick-flicks")
                .setApplicationId("1:1234567890:android:aaaaaaaaaaaaaaaa")
                .setApiKey("A" + "a".repeat(38)).build()
            val app = FirebaseApp.initializeApp(context.applicationContext, options, clientName)
            val auth = FirebaseAuth.getInstance(app).apply { useEmulator("10.0.2.2", 9099) }
            val db = FirebaseFirestore.getInstance(app).apply {
                firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build()
                useEmulator("10.0.2.2", 8181)
            }
            val fn = FirebaseFunctions.getInstance(app, "us-central1").apply { useEmulator("10.0.2.2", 5001) }
            return FlickRepository(auth, db, fn)
        }
        private var cached: FlickRepository? = null
    }
}
