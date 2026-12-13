package app.flickflicks.notifications

import android.util.Log
import app.flickflicks.data.FlickRepository
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FlickMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        val repository = FlickRepository.create(applicationContext)
        tokenUpdates.launch {
            try {
                repository.syncPushToken(token)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w("FlickFlicks", "Could not register renewed notification token", error)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        if (message.data[InvitationNotifications.TYPE] == InvitationNotifications.FRIEND_REQUEST) {
            val recipient = message.data["recipientUid"] ?: return
            val eventId = message.data["eventId"] ?: return
            val sender = message.data["senderUid"] ?: return
            InvitationNotifications.enqueueFriend(applicationContext, recipient, sender, eventId)
            return
        }
        if (message.data[InvitationNotifications.TYPE] != InvitationNotifications.INVITATION) return
        // FCM posts the server's notification payload when the app is in the background.
        // In the foreground the inbox posts the tray entry alongside the actionable banner.
        if (message.notification != null) return
        val invitationId = message.data[InvitationNotifications.INVITATION_ID]?.takeIf(String::isNotBlank) ?: return
        InvitationNotifications.show(this, invitationId)
    }

    companion object {
        private val tokenUpdates = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
