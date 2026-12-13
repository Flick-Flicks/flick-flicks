package app.flickflicks.ui.lobby

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flickflicks.R
import app.flickflicks.model.Group
import app.flickflicks.model.GroupStatus
import app.flickflicks.ui.theme.FlickColors
import kotlin.math.roundToInt

@Composable
internal fun LobbyListRow(
    group: Group,
    owned: Boolean,
    revealed: Boolean,
    editing: Boolean,
    enabled: Boolean,
    onReveal: (Boolean) -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!owned) {
        LobbySummary(group, owned, enabled, onOpen, modifier)
        return
    }
    val width = 68.dp
    val widthPx = with(LocalDensity.current) { width.toPx() }
    var drag by remember { mutableStateOf<Float?>(null) }
    val target = if (revealed) -widthPx else 0f
    val offset by animateFloatAsState(drag ?: target, if (drag != null) snap() else tween(185), label = "Reveal lobby trash")
    val dragState = rememberDraggableState { distance ->
        drag = ((drag ?: offset) + distance).coerceIn(-widthPx, 0f)
    }
    val deleteLabel = stringResource(R.string.lobby_remove_named, group.name)
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .draggable(
                state = dragState, orientation = Orientation.Horizontal, enabled = enabled && !editing,
                onDragStarted = { drag = offset },
                onDragStopped = { velocity ->
                    val position = drag ?: offset
                    val open = when {
                        velocity < -widthPx * 5 -> true
                        velocity > widthPx * 5 -> false
                        else -> position < -widthPx * .4f
                    }
                    drag = null
                    onReveal(open)
                },
            ),
    ) {
        if (offset < 0f) Box(Modifier.matchParentSize()) {
            Box(
                Modifier.align(AbsoluteAlignment.CenterRight).width(width).fillMaxHeight()
                    .background(FlickColors.Red)
                    .then(if (revealed && drag == null) Modifier
                        .clickable(enabled = enabled, role = Role.Button, onClick = onDelete)
                        .semantics { contentDescription = deleteLabel } else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_lobby_trash), null, Modifier.size(23.dp), tint = FlickColors.White)
            }
        }
        Box(Modifier.absoluteOffset { IntOffset(offset.roundToInt(), 0) }.background(FlickColors.Cream)) {
            LobbySummary(
                group, owned, enabled, onOpen = { if (revealed && !editing) onReveal(false) else onOpen() },
                modifier = Modifier.fillMaxWidth().semantics {
                    if (enabled) customActions = listOf(CustomAccessibilityAction(deleteLabel) { onDelete(); true })
                },
            )
        }
    }
}

@Composable
private fun LobbySummary(group: Group, owned: Boolean, enabled: Boolean, onOpen: () -> Unit, modifier: Modifier) {
    val status = when (group.status) {
        GroupStatus.WAITING -> stringResource(R.string.night_waiting, group.members.size)
        GroupStatus.VOTING -> stringResource(R.string.night_voting, group.round)
        GroupStatus.MATCHED -> stringResource(R.string.lobby_match_title)
        GroupStatus.FINISHED_NO_MATCH -> stringResource(if (group.round == 1) R.string.lobby_no_match else R.string.lobby_final_no_match)
    }
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).border(1.dp, FlickColors.Red, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(group.name, color = FlickColors.Red, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(if (owned) stringResource(R.string.night_host, status) else status, color = FlickColors.Muted, fontSize = 12.sp)
    }
}
