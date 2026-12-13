package app.flickflicks.notifications

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.flickflicks.data.FlickRepository
import app.flickflicks.navigation.FlickViewModel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Suppress("UNUSED_PARAMETER")
internal fun ComponentActivity.observeDeviceInbox(repository: FlickRepository, model: FlickViewModel) {
    val service = Intent(this, LocalInboxService::class.java)
    lifecycleScope.launch {
        repeatOnLifecycle(Lifecycle.State.RESUMED) {
            combine(repository.session, repository.pushEnabled) { session, enabled ->
                session != null && enabled && InvitationNotifications.canPost(this@observeDeviceInbox)
            }.distinctUntilChanged().collect { enabled ->
                if (enabled) ContextCompat.startForegroundService(this@observeDeviceInbox, service)
                else stopService(service)
            }
        }
    }
}
