package app.flickflicks

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.ParcelFileDescriptor
import android.view.accessibility.AccessibilityNodeInfo
import android.app.NotificationManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.flickflicks.data.FlickRepository
import app.flickflicks.navigation.FlickViewModel
import app.flickflicks.notifications.InvitationNotifications
import app.flickflicks.notifications.friendNotificationTag
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SystemInboxNotificationTest {
    @Test fun friendRequestsAndInvitesReachTheShadeWithActivityResumedStoppedAndDestroyed() = runBlocking {
        val device = InstrumentationRegistry.getInstrumentation()
        val context = device.targetContext
        val guest = FlickRepository.create(context)
        assumeTrue("Use a dedicated local device with no signed-in account", guest.isLocal && guest.session.value == null)
        val manager = context.getSystemService(NotificationManager::class.java)
        val tag = UUID.randomUUID().toString().take(8)
        val host = FlickRepository.localClient(context, "tray-host-$tag")
        val hostName = "host_$tag"
        val guestName = "guest_$tag"
        val password = "Local-${UUID.randomUUID()}"

        suspend fun awaitPosted(id: String, present: Boolean) = withTimeout(30_000) {
            while (manager.activeNotifications.any { it.tag == id } != present) delay(100)
        }
        try {
            withTimeout(120_000) {
                host.signUp(hostName, "$hostName@example.test", password)
                guest.signUp(guestName, "$guestName@example.test", password)
                guest.setPushEnabled(true)
                val uid = requireNotNull(guest.session.value).uid
                val friendId = friendNotificationTag(uid, requireNotNull(host.session.value).uid)
                ActivityScenario.launch(MainActivity::class.java).use { activity ->
                    assertTrue("Allow Android notifications on the test device", InvitationNotifications.canPost(context))
                    lateinit var model: FlickViewModel
                    activity.onActivity { model = ViewModelProvider(it)[FlickViewModel::class.java] }
                    model.state.first { it.connectionsLoaded && !it.invitationsLoading && it.notificationsEnabled }
                    val automation = device.uiAutomation
                    automation.serviceInfo = automation.serviceInfo.apply {
                        flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
                    }
                    fun shade(command: String) {
                        ParcelFileDescriptor.AutoCloseInputStream(
                            automation.executeShellCommand("cmd statusbar $command")
                        ).use { it.readBytes() }
                    }
                    fun containsBody(node: AccessibilityNodeInfo, body: String): Boolean =
                        node.text?.toString() == body ||
                            (0 until node.childCount).any { index -> node.getChild(index)?.let { containsBody(it, body) } == true }

                    suspend fun checkShade(body: String) {
                        shade("expand-notifications")
                        try {
                            withTimeout(15_000) {
                                while (automation.windows.none { window ->
                                    val root = window.root
                                    root?.packageName == "com.android.systemui" && containsBody(root, body)
                                }) delay(150)
                            }
                        } finally {
                            shade("collapse")
                        }
                    }
                    suspend fun receiveBoth() {
                        host.setFollow(guestName, true)
                        awaitPosted(friendId, true)
                        checkShade(context.getString(R.string.friends_notification))
                        guest.respondToFriend(hostName, true)
                        awaitPosted(friendId, false)
                        val group = host.createGroup("Movie night", UUID.randomUUID().toString())
                        host.inviteFriend(group, guestName)
                        val inviteId = guest.invitations(uid).first { list -> list.any { it.groupId == group } }
                            .first { it.groupId == group }.id
                        awaitPosted(inviteId, true)
                        checkShade(context.getString(R.string.notification_body))
                        guest.respondToInvitation(inviteId, false)
                        awaitPosted(inviteId, false)
                    }
                    receiveBoth()
                    guest.setFollow(hostName, false)
                    model.state.first { it.connections.none { connection -> connection.username == hostName } }
                    assertTrue(device.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME))
                    while (activity.state != Lifecycle.State.CREATED) delay(100)
                    receiveBoth()
                    guest.setFollow(hostName, false)
                    model.state.first { it.connections.none { connection -> connection.username == hostName } }
                    activity.moveToState(Lifecycle.State.DESTROYED)
                    receiveBoth()
                }
            }
        } finally {
            try {
                if (guest.session.value?.email == "$guestName@example.test") guest.deleteAccount(password)
            } finally {
                if (host.session.value?.email == "$hostName@example.test") host.deleteAccount(password)
            }
        }
    }
}
