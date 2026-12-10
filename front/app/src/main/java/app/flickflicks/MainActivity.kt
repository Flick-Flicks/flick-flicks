package app.flickflicks

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import app.flickflicks.push.Push
import app.flickflicks.ui.AppViewModel
import app.flickflicks.ui.FlickApp
import app.flickflicks.ui.theme.FlickTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.setPush(true) {}
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        Push.createChannel(this)
        if (savedInstanceState == null) handle(intent)
        // Invitations arrive as notifications: ask once, on Android 13+, when the production project is used.
        if (savedInstanceState == null && vm.repo.isProduction && vm.repo.currentUid != null && Push.isEnabled(this) &&
            !Push.hasPermission(this) && Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent { FlickTheme { FlickApp(vm) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** A tap on an invitation notification opens the invitation inbox. */
    private fun handle(intent: Intent?) {
        val id = intent?.getStringExtra(Push.EXTRA_INVITATION_ID) ?: return
        vm.openInvitation(id)
    }
}
