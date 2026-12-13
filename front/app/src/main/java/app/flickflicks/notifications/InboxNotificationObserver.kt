package app.flickflicks.notifications

import app.flickflicks.model.Connection
import app.flickflicks.navigation.FlickUiState

internal data class InboxSnapshot(
    val uid: String?,
    val enabled: Boolean,
    val friends: Set<String>?,
    val invites: Set<String>?,
)

internal fun List<Connection>.pendingFriendTags(uid: String): Set<String> =
    filter { it.followsYou && !it.following }.mapNotNull { it.uid?.let { sender -> friendNotificationTag(uid, sender) } }.toSet()

internal class InboxNotificationObserver(
    private val isLocal: Boolean,
    private val enqueue: (uid: String, id: String, friend: Boolean) -> Unit,
    private val cancel: (id: String) -> Unit,
) {
    private var previous: InboxSnapshot? = null

    fun update(state: FlickUiState, appVisible: Boolean) {
        val uid = state.session?.uid
        update(InboxSnapshot(uid, state.notificationsEnabled,
            if (uid != null && state.connectionsLoaded) state.connections.pendingFriendTags(uid) else null,
            if (!state.invitationsLoading) state.invitations.map { it.id }.toSet() else null), appVisible)
    }

    fun update(current: InboxSnapshot, appVisible: Boolean) {
        val old = previous
        previous = current
        val uid = old?.uid ?: return
        if (current.uid != uid || (old.enabled && !current.enabled)) {
            old.friends.orEmpty().forEach(cancel)
            old.invites.orEmpty().forEach(cancel)
            return
        }
        val enabled = old.enabled && current.enabled
        changes(uid, old.friends, current.friends, friend = true, deliver = enabled && isLocal)
        changes(uid, old.invites, current.invites, friend = false, deliver = enabled && (isLocal || appVisible))
    }

    private fun changes(uid: String, before: Set<String>?, after: Set<String>?, friend: Boolean, deliver: Boolean) {
        if (before == null || after == null || before == after) return
        for (id in before - after) cancel(id)
        if (deliver) for (id in after - before) enqueue(uid, id, friend)
    }
}
