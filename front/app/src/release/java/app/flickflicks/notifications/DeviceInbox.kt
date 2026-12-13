package app.flickflicks.notifications

import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import app.flickflicks.data.FlickRepository
import app.flickflicks.navigation.FlickViewModel
import kotlinx.coroutines.launch

internal fun ComponentActivity.observeDeviceInbox(repository: FlickRepository, model: FlickViewModel) {
    val observer = InboxNotificationObserver(
        isLocal = repository.isLocal,
        enqueue = { uid, id, friend -> InvitationNotifications.enqueue(applicationContext, uid, id, friend) },
        cancel = { id -> InvitationNotifications.cancel(applicationContext, id) },
    )
    lifecycleScope.launch {
        model.state.collect { observer.update(it, InvitationNotifications.appVisible) }
    }
}
