package app.flickflicks.notifications

import app.flickflicks.navigation.FlickUiState

/** The local inbox delivers both types. FCM handles remote friend requests and background lobby invitations. */
internal class InboxNotificationObserver(
    private val isLocal: Boolean,
    private val enqueue: (uid: String, id: String, friend: Boolean) -> Unit,
    private val cancel: (id: String) -> Unit,
) {
    private var previous: FlickUiState? = null

    fun update(current: FlickUiState, appVisible: Boolean) {
        val old = previous
        previous = current
        val uid = old?.session?.uid ?: return
        val sameAccount = current.session?.uid == uid
        if (!sameAccount || (old.notificationsEnabled && !current.notificationsEnabled)) {
            friendIds(old, uid).forEach(cancel)
            old.invitations.forEach { cancel(it.id) }
            return
        }
        val enabled = old.notificationsEnabled && current.notificationsEnabled
        if (old.connectionsLoaded && current.connectionsLoaded && old.connections !== current.connections) {
            changes(uid, friendIds(old, uid), friendIds(current, uid), friend = true, deliver = enabled && isLocal)
        }
        if (!old.invitationsLoading && !current.invitationsLoading && old.invitations !== current.invitations) {
            changes(uid, old.invitations.map { it.id }.toSet(), current.invitations.map { it.id }.toSet(),
                friend = false, deliver = enabled && (isLocal || appVisible))
        }
    }

    private fun friendIds(state: FlickUiState, uid: String): Set<String> =
        state.followRequests.mapNotNull { it.uid?.let { sender -> friendNotificationTag(uid, sender) } }.toSet()

    private fun changes(uid: String, before: Set<String>, after: Set<String>, friend: Boolean, deliver: Boolean) {
        for (id in before - after) cancel(id)
        if (deliver) for (id in after - before) enqueue(uid, id, friend)
    }
}
