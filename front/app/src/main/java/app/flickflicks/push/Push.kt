package app.flickflicks.push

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
import androidx.core.content.edit
import app.flickflicks.MainActivity
import app.flickflicks.R
import app.flickflicks.data.FlickRepository
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/** Firebase Cloud Messaging for invitations, following the backend contract (data: type, invitationId, groupId). */
object Push {
    const val EXTRA_INVITATION_ID = "invitationId"
    private const val PREFS = "push"
    private const val KEY_ENABLED = "enabled"

    fun isEnabled(context: Context) = context.getSharedPreferences(PREFS, 0).getBoolean(KEY_ENABLED, true)
    private fun setEnabled(context: Context, enabled: Boolean) =
        context.getSharedPreferences(PREFS, 0).edit { putBoolean(KEY_ENABLED, enabled) }

    fun hasPermission(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(
            context.getString(R.string.invitation_channel_id), context.getString(R.string.invitation_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ))
    }

    /** Links this phone to the signed-in account. Only the production Firebase project can deliver pushes. */
    suspend fun register(context: Context, repo: FlickRepository) {
        check(repo.isProduction) { "Push notifications need the production Firebase project." }
        repo.setPushDevice(FirebaseMessaging.getInstance().token.await(), true)
        setEnabled(context, true)
    }

    /** Unlinks this phone, for example before signing out. */
    suspend fun unregister(context: Context, repo: FlickRepository, remember: Boolean = true) {
        if (remember) setEnabled(context, false)
        if (!repo.isProduction || repo.currentUid == null) return
        repo.setPushDevice(FirebaseMessaging.getInstance().token.await(), false)
    }

    fun openInvitationIntent(context: Context, invitationId: String?) =
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_INVITATION_ID, invitationId ?: "")
        }
}

class FlickMessagingService : FirebaseMessagingService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        val repo = FlickRepository.get(this)
        if (!repo.isProduction || repo.currentUid == null || !Push.isEnabled(this)) return
        scope.launch { runCatching { repo.setPushDevice(token, true) } }
    }

    /** Called while the app is in the foreground: Android only shows the notification itself in the background. */
    override fun onMessageReceived(message: RemoteMessage) {
        if (message.data["type"] != "groupInvitation" || !Push.hasPermission(this)) return
        val invitationId = message.data["invitationId"]
        val tap = PendingIntent.getActivity(this, invitationId.hashCode(), Push.openInvitationIntent(this, invitationId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, getString(R.string.invitation_channel_id))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(message.notification?.title ?: getString(R.string.app_name))
            .setContentText(message.notification?.body ?: "You have a new movie night invitation.")
            .setAutoCancel(true)
            .setContentIntent(tap)
            .build()
        try {
            NotificationManagerCompat.from(this).notify(invitationId, 0, notification)
        } catch (_: SecurityException) {
            // The user revoked the permission meanwhile: the invitation stays in the in-app inbox.
        }
    }
}
