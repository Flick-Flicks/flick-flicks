package app.flickflicks.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import app.flickflicks.R
import app.flickflicks.data.ProfileState
import app.flickflicks.push.Push
import app.flickflicks.ui.AppViewModel
import app.flickflicks.ui.Screen
import app.flickflicks.ui.components.BackArrow
import app.flickflicks.ui.components.Chevron
import app.flickflicks.ui.components.FlickDialog
import app.flickflicks.ui.components.FlickSwitch
import app.flickflicks.ui.components.SystemBarIcons
import app.flickflicks.ui.theme.Flick
import app.flickflicks.ui.theme.FlickType

private const val SUPPORT_URL = "https://github.com/Flick-Flicks/flick-flicks/issues"

/** White card of the settings frame: radius 9 with a soft drop shadow. */
@Composable
private fun SettingsCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(9.dp)
    Box(modifier.widthIn(max = 420.dp).fillMaxWidth().shadow(10.dp, shape, ambientColor = Color(0x40000000), spotColor = Color(0x40000000))
        .background(Color.White, shape)) { content() }
}

@Composable
private fun SettingsRow(icon: Int, label: String, onClick: () -> Unit) {
    SettingsCard {
        Row(Modifier.fillMaxWidth().height(47.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            Image(painterResource(icon), null, Modifier.size(26.dp))
            Text(label, style = FlickType.BrawlerBold.copy(fontSize = FlickType.BrawlerBold.fontSize * 1.1f), color = Color.Black)
        }
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val profile by vm.profile.collectAsState()
    val username = (profile as? ProfileState.Ready)?.username.orEmpty()
    var expanded by remember { mutableStateOf(true) }
    var push by remember { mutableStateOf(Push.isEnabled(context) && Push.hasPermission(context) && vm.repo.isProduction) }
    var confirmDelete by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) { vm.setPush(true) {}; push = true }
        else vm.message = "Allow notifications in the system settings to receive invitations."
    }

    SystemBarIcons(dark = true)
    Column(Modifier.fillMaxSize().background(Flick.SettingsGrey).statusBarsPadding().navigationBarsPadding()
        .verticalScroll(rememberScrollState())) {
        Row(Modifier.padding(start = 6.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            BackArrow({ vm.back() }, Color.Black)
            Spacer(Modifier.size(8.dp))
            Text("SETTINGS", style = FlickType.Brand, color = Color.Black)
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 41.dp).padding(top = 80.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(29.dp)) {
            SettingsCard {
                Column {
                    Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("Profile Settings", Modifier.weight(1f), style = FlickType.BrawlerBold.copy(fontSize = FlickType.BrawlerBold.fontSize * 0.95f),
                            color = Color.Black)
                        Chevron(up = expanded, color = Color.Black)
                    }
                    AnimatedVisibility(expanded) {
                        Column(Modifier.padding(start = 19.dp, end = 19.dp, bottom = 19.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(52.dp).background(Flick.Maroon, CircleShape), contentAlignment = Alignment.Center) {
                                    Text(username.firstOrNull()?.uppercase().orEmpty(), style = FlickType.Brand, color = Color.White)
                                }
                                Spacer(Modifier.size(18.dp))
                                Column {
                                    Text(username, style = FlickType.BrawlerBold, color = Color.Black)
                                    Text(vm.repo.currentEmail.orEmpty(), style = FlickType.BrawlerTiny, color = Flick.SubtleText)
                                }
                            }
                            Text("Account settings · friends", style = FlickType.BrawlerSmall, color = Color.Black,
                                modifier = Modifier.clickable(role = Role.Button) { vm.navigate(Screen.Friends) }.padding(vertical = 4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Push Notifications", Modifier.weight(1f), style = FlickType.BrawlerBold, color = Color.Black)
                                FlickSwitch(push, { on ->
                                    vm.setPush(on) {
                                        if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    if (vm.repo.isProduction && (!on || Push.hasPermission(context))) push = on
                                }, "Push Notifications", enabled = !vm.busy)
                            }
                        }
                    }
                }
            }
            SettingsRow(R.drawable.ic_contact, "Contact us") {
                context.startActivity(Intent(Intent.ACTION_VIEW, SUPPORT_URL.toUri()))
            }
            SettingsRow(R.drawable.ic_logout, "Logout") { vm.signOut() }
            SettingsRow(R.drawable.ic_delete, "Delete account") { confirmDelete = true }
        }
    }

    if (confirmDelete) {
        FlickDialog("Delete account?", onDismiss = { confirmDelete = false }, confirm = "Delete", onConfirm = {
            confirmDelete = false
            vm.deleteAccount()
        }) { Text("Your sign-in is removed for good. Your username stays reserved.", style = FlickType.Body, color = Flick.Muted) }
    }
}
