package app.flickflicks.data

/** Status values written by the backend on `groups/{groupId}`. */
enum class NightStatus { WAITING, VOTING, MATCHED, FINISHED_NO_MATCH, UNKNOWN;
    companion object {
        fun of(value: String?) = entries.firstOrNull { it.name == value } ?: UNKNOWN
    }
}

data class Movie(val movieId: Long, val title: String, val overview: String, val posterPath: String?) {
    val posterUrl get() = posterPath?.let { "https://image.tmdb.org/t/p/w500$it" }
}

data class Filters(
    val genres: List<Long> = emptyList(),
    val maxMinutes: Long? = null,
    val yearFrom: Long? = null,
    val originalLanguage: String? = null,
    val minRating: Double? = null,
    val region: String = "FR",
    val providers: List<Long> = emptyList(),
) {
    /** Payload for `updateGroupFilters` and `startNextRound`: only the fields that are set. */
    fun toPayload(): Map<String, Any> = buildMap {
        if (genres.isNotEmpty()) put("genres", genres)
        maxMinutes?.let { put("maxMinutes", it) }
        yearFrom?.let { put("yearFrom", it) }
        originalLanguage?.let { put("originalLanguage", it) }
        minRating?.let { put("minRating", it) }
        put("region", region)
        if (providers.isNotEmpty()) put("providers", providers)
    }
}

data class Night(
    val id: String,
    val name: String,
    val ownerUid: String,
    val members: List<String>,
    val status: NightStatus,
    val movies: List<Movie>,
    val matchedMovieId: Long?,
    val totalVotes: Long,
    val round: Int,
    val filters: Filters,
    val createdAtMillis: Long,
) {
    val matchedMovie get() = movies.firstOrNull { it.movieId == matchedMovieId }
    fun isOwner(uid: String) = ownerUid == uid
}

data class Invitation(
    val id: String,
    val groupId: String,
    val groupName: String,
    val senderUsername: String,
    val status: String,
    val createdAtMillis: Long,
)

/** One entry of `profiles/{me}/connections`: the document id is the other person's uid. */
data class Connection(val uid: String, val username: String, val following: Boolean, val followsYou: Boolean) {
    val isFriend get() = following && followsYou
}

data class SearchResult(val username: String, val isSelf: Boolean, val following: Boolean, val followsYou: Boolean)

data class CatalogOption(val id: Long, val name: String)
data class CatalogOptions(val region: String, val genres: List<CatalogOption>, val providers: List<CatalogOption>)

data class Provider(val id: Long, val name: String, val type: String) {
    val typeLabel get() = when (type) {
        "flatrate" -> "Subscription"
        "free" -> "Free"
        "ads" -> "With ads"
        "rent" -> "Rent"
        "buy" -> "Buy"
        else -> type
    }
}
data class Availability(val region: String, val providers: List<Provider>, val link: String?, val attribution: String?)

/** Profile of the signed-in account: [Loading] until Firestore answers, [Missing] until a username is chosen. */
sealed interface ProfileState {
    data object Loading : ProfileState
    data object Missing : ProfileState
    data class Ready(val username: String) : ProfileState
}

object Usernames {
    private val pattern = Regex("^[A-Za-z0-9_]{3,24}$")
    /** Mirrors the backend rule: 3 to 24 ASCII letters, digits or underscores, with at least one letter. */
    fun isValid(value: String) = pattern.matches(value) && value.any { it.isLetter() }
}
