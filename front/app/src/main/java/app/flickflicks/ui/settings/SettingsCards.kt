package app.flickflicks.ui.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flickflicks.R
import app.flickflicks.ui.theme.FlickColors
import app.flickflicks.ui.theme.FlickType

private val cardShape = RoundedCornerShape(9.dp)

@Composable
internal fun ProfileCard(
    username: String,
    displayName: String?,
    email: String?,
    notificationsEnabled: Boolean,
    onNotificationsChange: (Boolean) -> Unit,
    busy: Boolean,
    onFriends: () -> Unit,
    onEdit: (() -> Unit)?,
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    val disclosureState = stringResource(if (expanded) R.string.settings_expanded else R.string.settings_collapsed)
    val pushLabel = stringResource(R.string.settings_push)

    Surface(color = FlickColors.White, shape = cardShape, shadowElevation = 9.dp) {
        Column(Modifier.fillMaxWidth().animateContentSize().padding(bottom = if (expanded) 8.dp else 0.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 38.dp)
                    .semantics { stateDescription = disclosureState }
                    .clickable(role = Role.Button, onClick = { expanded = !expanded })
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SettingsLabel(stringResource(R.string.settings_profile))
                DisclosureChevron(expanded)
            }
            if (expanded) {
                val editModifier = if (onEdit == null) {
                    Modifier
                } else {
                    Modifier.clickable(enabled = !busy, role = Role.Button, onClick = onEdit)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().then(editModifier).padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(17.dp),
                ) {
                    Box(Modifier.size(52.dp).clip(CircleShape).background(FlickColors.Burgundy), contentAlignment = Alignment.Center) {
                        Text(username.take(1).uppercase(), color = FlickColors.White, fontSize = 21.sp)
                    }
                    Column {
                        SettingsLabel(displayName?.takeIf(String::isNotBlank) ?: username, size = 13)
                        if (email != null) Text(email, color = FlickColors.Muted, fontSize = 12.sp)
                        val details = if (onEdit != null) stringResource(R.string.settings_edit_profile) else null
                        if (details != null) {
                            Text(
                                text = details,
                                color = FlickColors.Muted,
                                fontFamily = FlickType.Serif,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.friends_settings),
                    fontFamily = FlickType.Serif,
                    fontSize = 12.sp,
                    color = FlickColors.Black,
                    modifier = Modifier.fillMaxWidth().clickable(enabled = !busy, role = Role.Button, onClick = onFriends)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .toggleable(
                            value = notificationsEnabled,
                            enabled = !busy,
                            role = Role.Switch,
                            onValueChange = onNotificationsChange,
                        )
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SettingsLabel(pushLabel, modifier = Modifier.weight(1f))
                    Switch(
                        checked = notificationsEnabled,
                        onCheckedChange = null,
                        enabled = !busy,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = FlickColors.White,
                            checkedTrackColor = FlickColors.Burgundy,
                            uncheckedThumbColor = FlickColors.Burgundy,
                            uncheckedTrackColor = FlickColors.SettingsGray,
                            uncheckedBorderColor = FlickColors.SettingsGray,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsAction(label: String, icon: SettingsIcon, onClick: () -> Unit, enabled: Boolean) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        color = FlickColors.White,
        shape = cardShape,
        shadowElevation = 9.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SettingsActionIcon(icon)
            SettingsLabel(label)
        }
    }
}

@Composable
private fun SettingsLabel(text: String, modifier: Modifier = Modifier, size: Int = 12) {
    Text(
        text = text,
        color = FlickColors.Black,
        fontFamily = FlickType.Serif,
        fontSize = size.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier,
    )
}

@Composable
private fun DisclosureChevron(expanded: Boolean) {
    Canvas(Modifier.size(14.dp)) {
        val rise = size.height * 0.14f * if (expanded) 1 else -1
        val left = Offset(size.width * 0.25f, center.y - rise)
        val middle = Offset(center.x, center.y + rise)
        val right = Offset(size.width * 0.75f, center.y - rise)
        drawLine(FlickColors.Black, left, middle, strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
        drawLine(FlickColors.Black, middle, right, strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
    }
}

internal enum class SettingsIcon { Contact, Logout, Delete }

@Composable
private fun SettingsActionIcon(icon: SettingsIcon) {
    val asset = when (icon) {
        SettingsIcon.Contact -> R.drawable.ic_contact
        SettingsIcon.Logout -> R.drawable.ic_logout
        SettingsIcon.Delete -> R.drawable.ic_delete
    }
    Image(painterResource(asset), contentDescription = null, modifier = Modifier.size(26.dp))
}
