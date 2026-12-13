package app.flickflicks.navigation

import app.flickflicks.data.LiveGroup
import app.flickflicks.data.LobbySnapshot
import app.flickflicks.model.GroupStatus
import app.flickflicks.model.InvitationStatus
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull

// One reader while the lobby is visible. Firestore remains the fast path. HTTPS
// can still reach the server when a half-open Watch stream stops delivering data.
internal class LobbySync(
    private val state: MutableStateFlow<FlickUiState>,
    private val local: Boolean,
    private val read: suspend (String, Long?) -> LobbySnapshot,
) {
    private val requests = Channel<String>(Channel.CONFLATED)

    fun refresh(id: String) {
        requests.trySend(id)
    }

    fun onLive(id: String, live: LiveGroup) {
        val current = state.value
        if (current.destination != Destination.Lobby(id)) return
        if (live.fromCache) {
            if (current.group == null && live.group != null) {
                state.update { it.withLobby(LobbySnapshot(live.group)) }
            }
            refresh(id)
        } else if (live.group == null) {
            state.update { it.copy(group = null, groupLoading = false, syncDelayed = false) }
        } else {
            state.update { it.withLobby(LobbySnapshot(live.group)) }
        }
    }

    suspend fun monitor(id: String) {
        val uid = state.value.session?.uid ?: return
        fun isCurrent() = state.value.destination == Destination.Lobby(id) && state.value.session?.uid == uid
        var failures = 0
        // On resume the emulator may have suspended the old streaming connection.
        if (state.value.group != null) refresh(id)
        while (currentCoroutineContext().isActive && isCurrent()) {
            val before = state.value
            if (before.isFinished()) return
            val requested = withTimeoutOrNull(interval(before, failures)) { requests.receive() }
            if (!isCurrent()) return
            val latest = state.value
            if (requested != null && requested != id) continue
            if (requested == null && latest.group != before.group) continue
            if (latest.isFinished()) return
            if (latest.group == null && !latest.groupLoading) return

            val known = if (requested == null) latest.knownRevision(uid) else null
            if (requested != null) state.update { it.copy(refreshingLobby = true) }
            try {
                val snapshot = withTimeoutOrNull(8_000) { read(id, known) }
                if (!isCurrent()) return
                if (snapshot != null) {
                    failures = 0
                    state.update { it.withLobby(snapshot) }
                    continue
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (!isCurrent()) return
                if (error is FirebaseFunctionsException && error.code in unavailableRoom) {
                    state.update { it.copy(group = null, groupLoading = false, syncDelayed = false) }
                    return
                }
            } finally {
                if (isCurrent()) state.update { it.copy(refreshingLobby = false) }
            }
            if (state.value.group == latest.group) {
                failures++
                state.update { it.copy(syncDelayed = true) }
            }
        }
    }

    private fun interval(current: FlickUiState, failures: Int): Long = when {
        failures > 0 -> 2_000L shl (failures - 1).coerceAtMost(3)
        current.group == null || (current.group.status == GroupStatus.VOTING && current.votes == null) -> 2_000L
        local -> 4_000L
        current.group.status == GroupStatus.WAITING -> 12_000L
        else -> 20_000L
    }

    private fun FlickUiState.isFinished() = group?.status == GroupStatus.MATCHED ||
        (group?.status == GroupStatus.FINISHED_NO_MATCH && group.round == 2)

    // The group and its private subqueries may arrive separately.
    private fun FlickUiState.knownRevision(uid: String): Long? {
        val current = group ?: return null
        if (current.status == GroupStatus.VOTING && (votes == null || votesError != null)) return null
        if (current.status == GroupStatus.WAITING && current.ownerUid == uid) {
            val pending = sentInvitations.values.count { it == InvitationStatus.PENDING }
            if (current.pendingCount != pending || sentError != null) return null
        }
        return current.revision
    }

    private companion object {
        val unavailableRoom = setOf(
            FirebaseFunctionsException.Code.PERMISSION_DENIED,
            FirebaseFunctionsException.Code.NOT_FOUND,
        )
    }
}

// Both sources pass through this reducer. A delayed event cannot undo a join,
// return to a previous round, or clear a swipe confirmed in the same round.
internal fun FlickUiState.withLobby(snapshot: LobbySnapshot): FlickUiState {
    val next = snapshot.group ?: return copy(syncDelayed = false)
    if (group == null && !groupLoading) return this
    if (destination != Destination.Lobby(next.id) || (group?.revision ?: 0) > next.revision) return this
    val sameRound = group?.status == GroupStatus.VOTING &&
        next.status == GroupStatus.VOTING && group.round == next.round
    val currentVotes = votes.takeIf { sameRound }
    return copy(
        group = next, groupLoading = false, groupError = null, syncDelayed = false,
        votes = snapshot.votedIds?.let { currentVotes.orEmpty() + it } ?: currentVotes,
        votesError = votesError.takeIf { sameRound && snapshot.votedIds == null },
        sentInvitations = if (next.status == GroupStatus.WAITING) snapshot.sent ?: sentInvitations else emptyMap(),
        sentError = sentError.takeIf { snapshot.sent == null },
        groups = groups.map { if (it.id == next.id && it.revision < next.revision) next else it },
    )
}

internal fun FlickUiState.withSentInvitations(incoming: Map<String, InvitationStatus>): FlickUiState {
    // Each invitation has one immutable response. A stale PENDING event must not replace it.
    val decisions = sentInvitations.filterValues { it != InvitationStatus.PENDING }
    return copy(sentInvitations = incoming + decisions, sentError = null)
}
