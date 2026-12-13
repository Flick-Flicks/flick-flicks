package app.flickflicks.model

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
    val matchedMovie: Movie? get() = movies.firstOrNull { it.movieId == matchedMovieId }
}

enum class SwipeChoice(internal val wireValue: String) { PASS("pass"), LIKE("like") }
