package app.flickflicks.ui.lobby

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flickflicks.R
import app.flickflicks.model.CatalogOption
import app.flickflicks.ui.theme.FlickColors
import app.flickflicks.ui.theme.FlickType

@Composable
internal fun CategoryField(
    selectedIds: List<Int>,
    options: List<CatalogOption>,
    onSelect: (List<Int>) -> Unit,
    enabled: Boolean,
) {
    var expanded by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    val text = options.filter { it.id in selectedIds }.joinToString(", ") { it.name }
    val label = text.ifEmpty { stringResource(if (selectedIds.isEmpty()) R.string.lobby_category else R.string.lobby_category_current) }
    val expansion = stringResource(if (expanded) R.string.lobby_category_expanded else R.string.lobby_category_collapsed)
    val rotation = animateFloatAsState(if (expanded) 180f else 0f, tween(160), label = "Genre menu chevron")
    val focus = LocalFocusManager.current
    BoxWithConstraints(Modifier.width(222.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape).background(FlickColors.White)
                .border(2.dp, FlickColors.FieldRed, shape)
                .clickable(enabled = enabled && options.isNotEmpty(), role = Role.DropdownList) {
                    focus.clearFocus()
                    expanded = !expanded
                }.semantics { stateDescription = expansion }.padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(label, Modifier.weight(1f), color = if (selectedIds.isEmpty()) FlickColors.Muted else FlickColors.Burgundy,
                fontFamily = FlickType.Body, fontSize = 15.sp)
            Canvas(Modifier.size(16.dp).graphicsLayer { rotationZ = rotation.value }) {
                val tip = Offset(size.width * .5f, size.height * .66f)
                drawLine(FlickColors.GroupBurgundy, Offset(size.width * .15f, size.height * .37f), tip, 1.5.dp.toPx(), StrokeCap.Round)
                drawLine(FlickColors.GroupBurgundy, tip, Offset(size.width * .85f, size.height * .37f), 1.5.dp.toPx(), StrokeCap.Round)
            }
        }
        DropdownMenu(
            expanded = expanded && enabled, onDismissRequest = { expanded = false },
            modifier = Modifier.width(maxWidth).heightIn(max = 320.dp),
            offset = DpOffset(0.dp, 5.dp), shape = shape, containerColor = FlickColors.White,
            shadowElevation = 4.dp, border = BorderStroke(1.dp, FlickColors.LobbyBorder),
        ) {
            GenreRow(stringResource(R.string.lobby_category_any), selectedIds.isEmpty()) {
                expanded = false
                onSelect(emptyList())
            }
            options.forEach { genre ->
                key(genre.id) {
                    GenreRow(genre.name, genre.id in selectedIds) {
                        expanded = false
                        onSelect(listOf(genre.id))
                    }
                }
            }
        }
    }
}

@Composable
private fun GenreRow(name: String, checked: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(name, color = if (checked) FlickColors.Burgundy else FlickColors.Ink,
            fontFamily = FlickType.Serif, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 8.dp).clip(RoundedCornerShape(12.dp))
            .semantics { selected = checked }.then(if (checked) Modifier.background(FlickColors.Selected) else Modifier),
    )
}
