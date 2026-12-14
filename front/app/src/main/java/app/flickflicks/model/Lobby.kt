package app.flickflicks.model

import java.util.Random

data class Invitation(
    val id: String,
    val groupId: String,
    val groupName: String,
    val senderUsername: String,
)

enum class InvitationStatus { PENDING, ACCEPTED, DECLINED, EXPIRED }

enum class GroupStatus { WAITING, VOTING, MATCHED, FINISHED_NO_MATCH }

data class Group(
    val id: String,
    val name: String,
    val ownerUid: String,
    val members: List<String>,
    val status: GroupStatus,
    val movies: List<Movie>,
    val matchedMovieId: Long?,
    val round: Int,
    val filters: MovieFilters,
    val totalVotes: Int = 0,
    val revision: Long = 0,
    val pendingCount: Int = 0,
) {
    fun votingOrder(uid: String): List<Movie> {
        if (movies.size < 2) return movies
        val roundKey = "$id:$round"
        val openingCards = movies.shuffled(Random(roundKey.hashCode().toLong()))
        // A shared draw gives each seat a different opener while there are enough films.
        val seat = members.indexOf(uid).coerceAtLeast(0)
        val first = openingCards[seat % movies.size]
        val remaining = movies.filterNot { it.movieId == first.movieId }
        return listOf(first) + remaining.shuffled(Random("$roundKey:$uid".hashCode().toLong()))
    }

    val matchedMovie: Movie? get() = movies.firstOrNull { it.movieId == matchedMovieId }
}

enum class SwipeChoice(internal val wireValue: String) { PASS("pass"), LIKE("like") }
