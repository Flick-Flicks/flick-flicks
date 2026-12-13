package app.flickflicks.data

import app.flickflicks.model.Connection
import app.flickflicks.model.Group
import app.flickflicks.model.GroupStatus
import app.flickflicks.model.Invitation
import app.flickflicks.model.Movie
import app.flickflicks.model.MovieFilters
import app.flickflicks.model.WatchProvider
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

internal fun <T> DocumentReference.observe(
    metadata: MetadataChanges = MetadataChanges.EXCLUDE,
    decode: (DocumentSnapshot) -> T,
): Flow<T> = callbackFlow {
    val listener = addSnapshotListener(metadata) { snapshot, error ->
        if (error != null) close(error)
        else if (snapshot != null) runCatching { decode(snapshot) }
            .onSuccess { trySend(it) }
            .onFailure { close(it) }
    }
    awaitClose { listener.remove() }
}

internal fun <T> Query.observe(serverOnly: Boolean = false, decode: (QuerySnapshot) -> T): Flow<T> = callbackFlow {
    val metadata = if (serverOnly) MetadataChanges.INCLUDE else MetadataChanges.EXCLUDE
    val listener = addSnapshotListener(metadata) { snapshot, error ->
        if (error != null) close(error)
        else if (snapshot != null && (!serverOnly || !snapshot.metadata.isFromCache)) runCatching { decode(snapshot) }
            .onSuccess { trySend(it) }
            .onFailure { close(it) }
    }
    awaitClose { listener.remove() }
}

internal fun DocumentSnapshot.toGroup(): Group? = data?.toGroup(id)

internal fun Map<*, *>.toGroup(id: String): Group? {
    val fields = this
    val status = GroupStatus.entries.firstOrNull { it.name == fields["status"] } ?: return null
    return Group(
        id = id,
        pendingCount = fields.number("pendingCount")?.toInt() ?: 0,
        revision = fields.number("revision")?.toLong() ?: 0,
        totalVotes = fields.number("totalVotes")?.toInt() ?: 0,
        name = fields.string("name"),
        ownerUid = fields.string("ownerUid"),
        members = (fields["members"] as? List<*>)?.filterIsInstance<String>().orEmpty(),
        status = status,
        movies = fields.objects("movies").mapNotNull { movie ->
            val id = movie.number("movieId")?.toLong() ?: return@mapNotNull null
            Movie(
                movieId = id,
                title = movie.string("title"),
                overview = movie.string("overview"),
                posterPath = movie["posterPath"] as? String,
                isDemo = fields["catalogSource"] == "demo",
            )
        },
        matchedMovieId = fields.number("matchedMovieId")?.toLong(),
        round = fields.number("round")?.toInt() ?: 1,
        filters = (fields["filters"] as? Map<*, *>)?.toFilters() ?: MovieFilters(),
    )
}

internal fun DocumentSnapshot.toInvitation(): Invitation? {
    val fields = data ?: return null
    if (fields["status"] != "PENDING") return null
    return Invitation(id, fields.string("groupId"), fields.string("groupName"), fields.string("senderUsername"))
}

internal fun Map<*, *>.toConnection(uid: String? = null) = Connection(
    uid = uid,
    username = string("username"),
    following = this["following"] == true,
    followsYou = this["followsYou"] == true,
    isSelf = this["isSelf"] == true,
)

internal fun Map<*, *>.toWatchProviders(): List<WatchProvider> = objects("providers").mapNotNull { item ->
    val id = item.number("id")?.toInt() ?: return@mapNotNull null
    WatchProvider(id, item.string("name"), item.string("type"))
}

private fun Map<*, *>.toFilters() = MovieFilters(
    genres = integers("genres"),
    providers = integers("providers"),
    maxMinutes = number("maxMinutes")?.toInt(),
    yearFrom = number("yearFrom")?.toInt(),
    originalLanguage = this["originalLanguage"] as? String,
    minRating = number("minRating")?.toDouble(),
    region = this["region"] as? String ?: "FR",
)

internal fun MovieFilters.toPayload(): Map<String, Any> = buildMap {
    put("genres", genres)
    put("providers", providers)
    put("region", region)
    maxMinutes?.let { put("maxMinutes", it) }
    yearFrom?.let { put("yearFrom", it) }
    originalLanguage?.let { put("originalLanguage", it) }
    minRating?.let { put("minRating", it) }
}

internal fun Map<*, *>.string(key: String): String = (this[key] as? String).orEmpty()
internal fun Map<*, *>.number(key: String): Number? = this[key] as? Number
private fun Map<*, *>.objects(key: String): List<Map<*, *>> =
    (this[key] as? List<*>)?.filterIsInstance<Map<*, *>>().orEmpty()
private fun Map<*, *>.integers(key: String): List<Int> =
    (this[key] as? List<*>)?.filterIsInstance<Number>()?.map { it.toInt() }.orEmpty()
