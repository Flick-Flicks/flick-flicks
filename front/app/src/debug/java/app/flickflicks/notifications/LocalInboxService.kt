package app.flickflicks.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.edit
import app.flickflicks.R
import app.flickflicks.data.FlickRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch

/** Debug builds have no FCM transport. Keep the opted-in listener independent of the activity/task. */
internal class LocalInboxService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val repository by lazy { FlickRepository.create(this) }
    private val checkpoint by lazy { getSharedPreferences("local-notification-inbox", MODE_PRIVATE) }
    private val observer = InboxNotificationObserver(true,
        enqueue = { uid, id, friend -> InvitationNotifications.enqueue(this, uid, id, friend) },
        cancel = { InvitationNotifications.cancel(this, it) },
    )

    override fun onCreate() {
        super.onCreate()
        val channel = "local_notification_listener"
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, getString(R.string.local_inbox_channel), NotificationManager.IMPORTANCE_LOW)
        )
        startForeground(1, NotificationCompat.Builder(this, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.local_inbox_channel))
            .setContentText(getString(R.string.local_inbox_listening))
            .setOngoing(true).setOnlyAlertOnce(true).build())

        scope.launch {
            combine(repository.session, repository.pushEnabled) { user, enabled -> user?.uid?.takeIf { enabled } }
                .distinctUntilChanged().collectLatest { uid ->
                    if (uid == null || !InvitationNotifications.canPost(this@LocalInboxService)) {
                        clearCheckpoint()
                        stopSelf()
                        return@collectLatest
                    }
                    if (checkpoint.getString("uid", null) != uid) clearCheckpoint()
                    observer.update(InboxSnapshot(uid, true, checkpoint.getStringSet("friends", null),
                        checkpoint.getStringSet("invites", null)), appVisible = false)
                    combine(repository.connections(uid, serverOnly = true), repository.invitations(uid, serverOnly = true)) { friends, invites ->
                        InboxSnapshot(uid, true, friends.pendingFriendTags(uid), invites.map { it.id }.toSet())
                    }.retryWhen { _, _ -> delay(3_000); true }.distinctUntilChanged().collect { inbox ->
                        if (repository.session.value?.uid != uid || !repository.pushEnabled.value) return@collect
                        observer.update(inbox, InvitationNotifications.appVisible)
                        checkpoint.edit {
                            putString("uid", uid)
                            putStringSet("friends", inbox.friends)
                            putStringSet("invites", inbox.invites)
                        }
                    }
                }
        }
    }

    private fun clearCheckpoint() {
        checkpoint.getStringSet("friends", null).orEmpty().forEach { InvitationNotifications.cancel(this, it) }
        checkpoint.getStringSet("invites", null).orEmpty().forEach { InvitationNotifications.cancel(this, it) }
        checkpoint.edit { clear() }
        observer.update(InboxSnapshot(null, false, null, null), appVisible = false)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() {
        scope.cancel()
        if (!repository.pushEnabled.value || repository.session.value?.uid != checkpoint.getString("uid", null) ||
            !InvitationNotifications.canPost(this)) clearCheckpoint()
        super.onDestroy()
    }
}
