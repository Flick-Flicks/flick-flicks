package app.flickflicks.data

import app.flickflicks.model.Group
import app.flickflicks.model.InvitationStatus

internal data class LiveGroup(val group: Group?, val fromCache: Boolean)

// A null group means the server confirmed the requested revision is still current.
internal data class LobbySnapshot(
    val group: Group?,
    val sent: Map<String, InvitationStatus>? = null,
    val votedIds: Set<Long>? = null,
)

internal fun Map<*, *>.toLobbySnapshot(groupId: String, knownRevision: Long?): LobbySnapshot {
    val revision = requireNotNull(number("revision")).toLong()
    if (revision == knownRevision) return LobbySnapshot(null)
    val group = requireNotNull((this["group"] as? Map<*, *>)?.toGroup(groupId))
    require(group.revision == revision)
    val sent = (this["sent"] as? List<*>)?.filterIsInstance<Map<*, *>>()?.associate {
        it.string("recipientUid") to InvitationStatus.valueOf(it.string("status"))
    }
    val votedIds = (this["votedIds"] as? List<*>)?.filterIsInstance<Number>()?.map { it.toLong() }?.toSet()
    return LobbySnapshot(group, sent, votedIds)
}
