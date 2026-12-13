package app.flickflicks.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.flickflicks.MainActivity
import app.flickflicks.R

internal fun friendNotificationTag(uid: String, sender: String) = "friend:$uid:$sender"

internal object InvitationNotifications {
    const val CHANNEL = "lobby_invitations"
    const val TYPE = "type"
    const val INVITATION = "groupInvitation"
    const val FRIEND_REQUEST = "friendRequest"
    @Volatile var appVisible = false
    private val queueHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private data class Notice(val uid: String, val id: String, val friend: Boolean)
    private val pending = ArrayDeque<Notice>()
    private var waitingForNext = false

    fun enqueueFriend(context: Context, uid: String, sender: String, eventId: String) {
        queueHandler.post {
            val prefs = context.getSharedPreferences("friend_notifications", Context.MODE_PRIVATE)
            val seen = prefs.getString("events", "").orEmpty().split('|').filter(String::isNotEmpty)
            if (eventId in seen) return@post
            prefs.edit().putString("events", (seen.takeLast(63) + eventId).joinToString("|")).apply()
            enqueue(context, uid, friendNotificationTag(uid, sender), friend = true)
        }
    }

    // Called on the main thread by the inbox observer or the messaging handler.
    fun enqueue(context: Context, uid: String, id: String, friend: Boolean) {
        val next = Notice(uid, id, friend)
        if (next in pending) return
        pending.addLast(next)
        if (!waitingForNext) showNext(context.applicationContext)
    }

    fun cancel(context: Context, id: String) {
        pending.removeAll { it.id == id }
        context.getSystemService(NotificationManager::class.java).cancel(id, 0)
    }

    private fun showNext(context: Context) {
        waitingForNext = false
        while (pending.isNotEmpty()) {
            val (uid, id, friend) = pending.removeFirst()
            val repo = app.flickflicks.data.FlickRepository.create(context)
            if (!repo.pushEnabled.value || repo.session.value?.uid != uid) continue
            show(context, id, friend)
            waitingForNext = true
            queueHandler.postDelayed({ showNext(context) }, 5000)
            return
        }
    }

    const val INVITATION_ID = "invitationId"

    fun createChannel(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.notification_channel), NotificationManager.IMPORTANCE_HIGH),
        )
    }

    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        val manager = context.getSystemService(NotificationManager::class.java)
        return NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun show(context: Context, invitationId: String, friend: Boolean = false) {
        createChannel(context)
        if (!canPost(context)) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(TYPE, if (friend) FRIEND_REQUEST else INVITATION)
            putExtra(INVITATION_ID, invitationId)
        }
        val launch = PendingIntent.getActivity(context, invitationId.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(if (friend) R.string.friends_requests else R.string.notification_title))
            .setContentText(context.getString(if (friend) R.string.friends_notification else R.string.notification_body))
            .setSilent(appVisible)
            .setOnlyAlertOnce(true)
            .setContentIntent(launch)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(invitationId, 0, notification)
    }
}
