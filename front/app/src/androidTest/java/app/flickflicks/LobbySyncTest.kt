package app.flickflicks

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.flickflicks.data.LiveGroup
import app.flickflicks.data.LobbySnapshot
import app.flickflicks.model.Group
import app.flickflicks.model.GroupStatus
import app.flickflicks.model.InvitationStatus
import app.flickflicks.model.MovieFilters
import app.flickflicks.model.Session
import app.flickflicks.navigation.Destination
import app.flickflicks.navigation.FlickUiState
import app.flickflicks.navigation.LobbySync
import app.flickflicks.navigation.withLobby
import app.flickflicks.navigation.withSentInvitations
import java.io.IOException
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LobbySyncTest {
    private val pending = Group("night", "Room", "a", listOf("a"), GroupStatus.WAITING,
        emptyList(), null, 1, MovieFilters(), revision = 2, pendingCount = 1)
    private val joined = pending.copy(members = listOf("a", "b"), revision = 3, pendingCount = 0)
    private val initial = FlickUiState(
        session = Session("a", null), destination = Destination.Lobby(pending.id), group = pending,
        sentInvitations = mapOf("b" to InvitationStatus.PENDING),
    )
    private val accepted = LobbySnapshot(joined, mapOf("b" to InvitationStatus.ACCEPTED))

    @Test
    fun lateEventsCannotUndoAJoinOrReplaceAnotherLobby() {
        val latest = initial.withLobby(accepted)
        assertEquals(latest, latest.withLobby(LobbySnapshot(pending, initial.sentInvitations)))
        assertEquals(latest, latest.withSentInvitations(initial.sentInvitations))
        assertEquals(latest, latest.withLobby(LobbySnapshot(joined.copy(id = "different", revision = 99))))
    }

    @Test
    fun votesAccumulateOnlyWithinTheSameRound() {
        val voting = joined.copy(status = GroupStatus.VOTING, revision = 4)
        val first = initial.withLobby(LobbySnapshot(voting, votedIds = setOf(1L, 2L)))
        val late = first.withLobby(LobbySnapshot(voting, votedIds = setOf(1L)))
        assertEquals(setOf(1L, 2L), late.votes)
        val second = late.withLobby(LobbySnapshot(voting.copy(round = 2, revision = 6)))
        assertNull(second.votes)
        assertEquals(second, second.withLobby(LobbySnapshot(voting)))
    }

    @Test
    fun streamAndHttpOutageKeepsTheLobbyAndRetriesWithoutATap() = runBlocking {
        val state = MutableStateFlow(initial)
        var attempts = 0
        val sync = LobbySync(state, local = true) { _, _ ->
            if (++attempts == 1) throw IOException("Offline")
            accepted
        }
        sync.onLive(pending.id, LiveGroup(pending, fromCache = true))
        val job = launch { sync.monitor(pending.id) }
        try {
            withTimeout(8_000) {
                assertEquals(pending, state.first { it.syncDelayed }.group)
                val recovered = state.first { it.group == joined }
                assertFalse(recovered.syncDelayed)
                assertEquals(2, attempts)
            }
        } finally {
            job.cancelAndJoin()
        }
    }
}
