package app.flickflicks

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.flickflicks.data.FlickRepository
import app.flickflicks.model.GroupStatus
import app.flickflicks.navigation.Destination
import app.flickflicks.navigation.FlickApp
import app.flickflicks.navigation.FlickViewModel
import app.flickflicks.notifications.InboxNotificationObserver
import app.flickflicks.notifications.InvitationNotifications
import app.flickflicks.ui.theme.FlickTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val repository by lazy { FlickRepository.create(applicationContext) }
    private val model by viewModels<FlickViewModel> {
        viewModelFactory {
            initializer { FlickViewModel(repository) }
        }
    }
    private var systemNotificationsAllowed by mutableStateOf(false)
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        systemNotificationsAllowed = InvitationNotifications.canPost(this)
        if (granted && systemNotificationsAllowed) model.setNotificationsEnabled(true)
        else model.notificationPermissionDenied(getString(R.string.notification_permission_needed))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        InvitationNotifications.createChannel(this)
        openNotification(intent)
        lifecycleScope.launch {
            val observer = InboxNotificationObserver(
                isLocal = repository.isLocal,
                enqueue = { uid, id, friend -> InvitationNotifications.enqueue(applicationContext, uid, id, friend) },
                cancel = { id -> InvitationNotifications.cancel(applicationContext, id) },
            )
            model.state.collect { observer.update(it, InvitationNotifications.appVisible) }
        }
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            LaunchedEffect(state.session?.uid) {
                if (state.session != null) syncNotificationRegistration()
            }
            val auth = !state.sessionLoading && !state.profileLoading && state.profile == null && state.profileError == null
            val swipe = state.group?.status == GroupStatus.VOTING && state.groupError == null && state.votesError == null
            val darkStatus = auth || swipe
            val darkNavigation = swipe || (auth && state.destination == Destination.Welcome)
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkStatus
                    isAppearanceLightNavigationBars = !darkNavigation
                }
            }
            val visibleState = if (systemNotificationsAllowed) state else state.copy(notificationsEnabled = false)
            FlickTheme { FlickApp(visibleState, model, ::openContact, ::setNotifications) }
        }
    }

    override fun onStart() {
        super.onStart()
        InvitationNotifications.appVisible = true
    }

    override fun onStop() {
        InvitationNotifications.appVisible = false
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        systemNotificationsAllowed = InvitationNotifications.canPost(this)
        lifecycleScope.launch { syncNotificationRegistration() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openNotification(intent)
    }

    private fun openNotification(intent: Intent) {
        if (intent.getStringExtra(InvitationNotifications.TYPE) == InvitationNotifications.FRIEND_REQUEST) {
            intent.removeExtra(InvitationNotifications.TYPE)
            model.openNotification("friends")
            return
        }
        if (intent.getStringExtra(InvitationNotifications.TYPE) != InvitationNotifications.INVITATION) return
        intent.getStringExtra(InvitationNotifications.INVITATION_ID)?.takeIf(String::isNotBlank)?.let(model::openNotification)
        intent.removeExtra(InvitationNotifications.INVITATION_ID)
    }

    private fun setNotifications(enabled: Boolean) {
        if (!enabled) {
            model.setNotificationsEnabled(false)
        } else if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (InvitationNotifications.canPost(this)) {
            model.setNotificationsEnabled(true)
        } else {
            model.notificationPermissionDenied(getString(R.string.notification_permission_needed))
        }
    }

    private suspend fun syncNotificationRegistration() {
        try {
            repository.syncPushToken()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            android.util.Log.w("FlickFlicks", "Could not refresh notification registration", error)
        }
    }

    private fun openContact() {
        val issues = "https://github.com/Flick-Flicks/flick-flicks/issues/new".toUri()
        try {
            startActivity(Intent(Intent.ACTION_VIEW, issues))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_browser, Toast.LENGTH_SHORT).show()
        }
    }
}
