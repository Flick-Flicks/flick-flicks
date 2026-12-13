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

internal object InvitationNotifications {
    const val CHANNEL = "lobby_invitations"
    const val TYPE = "type"
    const val INVITATION = "groupInvitation"
    const val FRIEND_REQUEST = "friendRequest"
    @Volatile var appVisible = false
    private val queueHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val pending = ArrayDeque<Pair<String, String>>()
    private var showingFriend = false

    fun enqueueFriend(context: Context, uid: String, eventId: String) {
        queueHandler.post {
            val prefs = context.getSharedPreferences("friend_notifications", Context.MODE_PRIVATE)
            val seen = prefs.getString("events", "").orEmpty().split('|').filter(String::isNotEmpty)
            if (eventId in seen) return@post
            prefs.edit().putString("events", (seen.takeLast(63) + eventId).joinToString("|")).apply()
            pending.addLast(uid to eventId)
            if (!showingFriend) showNext(context.applicationContext)
        }
    }

    private fun showNext(context: Context) {
        showingFriend = false
        while (pending.isNotEmpty()) {
            val (uid, id) = pending.removeFirst()
            val repo = app.flickflicks.data.FlickRepository.create(context)
            if (appVisible || !repo.pushEnabled.value || repo.session.value?.uid != uid) continue
            show(context, id, friend = true)
            showingFriend = true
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

    fun show(context: Context, invitationId: String, friend: Boolean = false) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        createChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(TYPE, if (friend) FRIEND_REQUEST else INVITATION)
            putExtra(INVITATION_ID, invitationId)
        }
        val launch = PendingIntent.getActivity(context, invitationId.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notification_title))
            .setContentText(context.getString(if (friend) R.string.friends_notification else R.string.notification_body))
            .setTimeoutAfter(if (friend) 5000L else 0L)
            .setContentIntent(launch)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(invitationId, 0, notification)
    }
}
