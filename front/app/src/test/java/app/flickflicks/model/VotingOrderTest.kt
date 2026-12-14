package app.flickflicks.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class VotingOrderTest {
    private val films = (1L..12L).map { Movie(it, "Film $it", "", null) }
    private val group = Group(
        id = "movie-night", name = "Movie night", ownerUid = "alice", members = listOf("alice", "bob"),
        status = GroupStatus.VOTING, movies = films, matchedMovieId = null, round = 1, filters = MovieFilters(),
    )

    @Test fun playersSeeDifferentOpenersAndTheSameCompleteCatalogue() {
        for (size in 2..films.size) {
            val lobby = group.copy(movies = films.take(size))
            val alice = lobby.votingOrder("alice")
            val bob = lobby.votingOrder("bob")
            assertNotEquals(alice.first(), bob.first())
            for (deck in listOf(alice, bob)) {
                assertEquals(size, deck.size)
                assertEquals(lobby.movies.toSet(), deck.toSet())
            }
        }
    }

    @Test fun orderSurvivesReopeningAndVoteUpdatesAndIsRedrawnForAnotherRoundOrLobby() {
        val order = group.votingOrder("alice")
        val reloaded = group.copy(movies = films.toList(), revision = 9, totalVotes = 3)
        assertEquals(order, reloaded.votingOrder("alice"))
        assertNotEquals(order, group.copy(round = 2).votingOrder("alice"))
        assertNotEquals(order, group.copy(id = "another-night").votingOrder("alice"))
    }

    @Test fun emptyAndSingleMovieSelectionsArePreserved() {
        for (size in 0..1) {
            val lobby = group.copy(movies = films.take(size))
            assertEquals(lobby.movies, lobby.votingOrder("bob"))
        }
    }
}
