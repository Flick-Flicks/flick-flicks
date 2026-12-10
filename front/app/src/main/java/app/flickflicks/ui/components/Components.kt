package app.flickflicks.ui.components

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.flickflicks.ui.theme.Flick
import app.flickflicks.ui.theme.FlickType

/** Dark status-bar icons on light pages (cream, grey), light icons on the maroon and gradient pages. */
@Composable
fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = dark
            isAppearanceLightNavigationBars = dark
        }
    }
}

/** The "←" glyph the mock-up uses as a back button (Brawler Bold 36). */
@Composable
fun BackArrow(onClick: () -> Unit, color: Color = Color.White, modifier: Modifier = Modifier) {
    Box(
        modifier.size(56.dp).clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Back" },
        contentAlignment = Alignment.Center,
    ) { Text("←", style = FlickType.Arrow, color = color) }
}

/** Text painted with a brush, as on the "CREATE YOUR ACCOUNT" and "CREATE A GROUP" titles. */
@Composable
fun GradientText(text: String, style: TextStyle, modifier: Modifier = Modifier, brush: Brush = Flick.ButtonGradient,
                 textAlign: TextAlign? = null) {
    Text(text.uppercase(), modifier, style = style.copy(brush = brush), textAlign = textAlign)
}

enum class PillStyle { Gradient, Filled, Outline, White, WhiteOutline, Wine }

/**
 * Every button of the mock-up is a pill. [PillStyle.Gradient] is the auth button (Bebas 24),
 * [PillStyle.Filled] and [PillStyle.Outline] the lobby buttons (Inter 16, 56 dp high).
 */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PillStyle = PillStyle.Filled,
    enabled: Boolean = true,
    loading: Boolean = false,
    height: Dp = 56.dp,
) {
    val radius = when (style) { PillStyle.Wine -> 18.dp; else -> height / 2 }
    val shape = RoundedCornerShape(radius)
    val (background, border, content) = when (style) {
        PillStyle.Gradient -> Triple(Flick.ButtonGradient, null, Color.White)
        PillStyle.Filled -> Triple(SolidColor(Flick.Brick), null, Color.White)
        PillStyle.Wine -> Triple(SolidColor(Flick.Wine), null, Color.White)
        PillStyle.Outline -> Triple(SolidColor(Color.Transparent), Flick.Brick, Flick.Brick)
        PillStyle.White -> Triple(SolidColor(Color(0xFFFFFEFE)), null, Color.Black)
        PillStyle.WhiteOutline -> Triple(SolidColor(Color.Transparent), Color.White, Color.White)
    }
    val textStyle = when (style) {
        PillStyle.Gradient -> FlickType.AuthButton
        PillStyle.White, PillStyle.WhiteOutline, PillStyle.Wine -> FlickType.BebasButton
        else -> FlickType.Button
    }
    val active = enabled && !loading
    Box(
        modifier.height(height).alpha(if (enabled) 1f else 0.5f).clip(shape).background(background, shape)
            .then(if (border != null) Modifier.border(if (style == PillStyle.Outline) 1.5.dp else 2.dp, border, shape) else Modifier)
            .clickable(enabled = active, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = text },
        contentAlignment = Alignment.Center,
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = content, strokeWidth = 2.dp)
        else Text(if (textStyle.fontFamily == FlickType.Button.fontFamily) text else text.uppercase(), style = textStyle,
            color = content, textAlign = TextAlign.Center, maxLines = 1)
    }
}

/** Outlined field of the auth screens: 43 dp high, 2 dp crimson border, radius 20, Brawler placeholder. */
@Composable
fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
) {
    FieldBox(value, onValueChange, placeholder, modifier.height(43.dp), RoundedCornerShape(20.dp), Color.Transparent,
        FlickType.Field.copy(color = Flick.InkMenu), FlickType.Field.copy(color = Flick.PlaceholderGrey),
        keyboardType, password, imeAction, onDone, startPadding = 14.dp)
}

/** Field of the "Create a group" screen: white, 44 dp high, radius 16, Inter 15. */
@Composable
fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Done,
    onDone: () -> Unit = {},
    trailing: (@Composable () -> Unit)? = null,
) {
    FieldBox(value, onValueChange, placeholder, modifier.height(44.dp), RoundedCornerShape(16.dp), Color.White,
        FlickType.Input.copy(color = Flick.Ink), FlickType.Input.copy(color = Flick.Placeholder),
        KeyboardType.Text, false, imeAction, onDone, startPadding = 16.dp, trailing = trailing)
}

@Composable
private fun FieldBox(
    value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier,
    shape: RoundedCornerShape, fill: Color, textStyle: TextStyle, placeholderStyle: TextStyle,
    keyboardType: KeyboardType, password: Boolean, imeAction: ImeAction, onDone: () -> Unit, startPadding: Dp,
    trailing: (@Composable () -> Unit)? = null,
) {
    BasicTextField(
        value = value, onValueChange = onValueChange, singleLine = true, textStyle = textStyle,
        cursorBrush = SolidColor(Flick.Crimson),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboardType, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }, onSearch = { onDone() }),
        modifier = modifier.semantics { contentDescription = placeholder }.testTag(placeholder),
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxWidth().background(fill, shape).border(2.dp, Flick.Crimson, shape)
                    .padding(start = startPadding, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(placeholder, style = placeholderStyle, maxLines = 1)
                    inner()
                }
                trailing?.invoke()
            }
        },
    )
}

/** Category dropdown of the "category" component set: closed field, then a card listing the options. */
@Composable
fun <T> Dropdown(
    label: String,
    selected: T?,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelect: (T?) -> Unit,
    modifier: Modifier = Modifier,
    noneLabel: String? = null,
    enabled: Boolean = true,
) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().height(44.dp).clip(shape).background(Color.White, shape).border(2.dp, Flick.Crimson, shape)
                .clickable(enabled = enabled, role = Role.DropdownList) { open = !open }
                .semantics { contentDescription = label }
                .padding(start = 16.dp, end = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(selected?.let(optionLabel) ?: label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = FlickType.Input, color = if (selected == null) Flick.Placeholder else Flick.Maroon)
            Chevron(up = open, color = Flick.Wine)
        }
        AnimatedVisibility(open, enter = fadeIn(), exit = fadeOut()) {
            val cardShape = RoundedCornerShape(16.dp)
            Column(
                Modifier.padding(top = 6.dp).fillMaxWidth()
                    .shadow(12.dp, cardShape, ambientColor = Color(0x1A471717), spotColor = Color(0x1A471717))
                    .background(Color.White, cardShape).border(1.dp, Flick.MenuLine, cardShape).padding(5.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val entries: List<T?> = (if (noneLabel != null) listOf(null) else emptyList<T?>()) + options
                entries.forEach { option ->
                    val isSelected = option == selected
                    Box(
                        Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(11.dp))
                            .background(if (isSelected) Flick.MenuSelected else Color.White)
                            .clickable { onSelect(option); open = false }.padding(horizontal = 11.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(option?.let(optionLabel) ?: noneLabel.orEmpty(), style = FlickType.Menu,
                            color = if (isSelected) Flick.Maroon else Flick.InkMenu)
                    }
                }
            }
        }
    }
}

@Composable
fun Chevron(up: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(12.dp, 6.dp)) {
        val path = Path().apply {
            if (up) { moveTo(0f, size.height); lineTo(size.width / 2, 0f); lineTo(size.width, size.height) }
            else { moveTo(0f, 0f); lineTo(size.width / 2, size.height); lineTo(size.width, 0f) }
        }
        drawPath(path, color, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Magnifier of the "Invite Friends" header. */
@Composable
fun SearchIcon(onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Color(0xFF1E1E1E)) {
    Box(modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
        .semantics { contentDescription = "Find friends" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(16.dp)) {
            val stroke = 2.dp.toPx()
            val r = size.width * 0.33f
            val c = Offset(size.width * 0.42f, size.height * 0.42f)
            drawCircle(color, r, c, style = Stroke(stroke))
            drawLine(color, Offset(c.x + r * 0.75f, c.y + r * 0.75f), Offset(size.width * 0.92f, size.height * 0.92f), stroke, StrokeCap.Round)
        }
    }
}

/** Round avatar with the person's initial, coloured like the mock-up's friend chips. */
@Composable
fun InitialAvatar(name: String, size: Dp = 30.dp, colors: Pair<Color, Color> = avatarColors(name)) {
    Box(Modifier.size(size).background(colors.first, CircleShape), contentAlignment = Alignment.Center) {
        Text(name.firstOrNull()?.uppercase() ?: "?", style = FlickType.Initial.copy(fontSize = FlickType.Initial.fontSize * (size / 30.dp)),
            color = colors.second)
    }
}

fun avatarColors(name: String) = Flick.AvatarColors[Math.floorMod(name.lowercase().hashCode(), Flick.AvatarColors.size)]

/** Friend chip of the "Invite Friends" grid: 136 x 42, radius 16, 1 dp border. */
@Composable
fun FriendChip(name: String, modifier: Modifier = Modifier, selected: Boolean = false, note: String? = null,
               onClick: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.widthIn(min = 136.dp).height(42.dp).clip(shape)
            .background(if (selected) Flick.MenuSelected else Color.White, shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) Flick.Crimson else Flick.Line, shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Checkbox, onClick = onClick) else Modifier)
            .semantics { contentDescription = name }
            .padding(start = 12.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        InitialAvatar(name)
        Column(Modifier.weight(1f, fill = false)) {
            Text(name, style = FlickType.Chip, color = if (selected) Flick.Maroon else Flick.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (note != null) Text(note, style = FlickType.BrawlerTiny, color = Flick.Placeholder, maxLines = 1)
        }
    }
}

/** Card of the invitation screen: label in small caps and a title (#FFFAF6, radius 16). */
@Composable
fun InfoCard(label: String, title: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null,
             content: @Composable () -> Unit = {}) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(Flick.CardCream, shape).border(1.dp, Flick.CardLine, shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label.uppercase(), style = FlickType.Label, color = Flick.Muted, textAlign = TextAlign.Center)
        Text(title, style = FlickType.CardTitle, color = Flick.InkDeep, textAlign = TextAlign.Center)
        content()
    }
}

/** Light header "Invite Friends" with the divider under it. */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(start = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = FlickType.Section, color = Flick.Ink)
            action?.invoke()
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Flick.Line))
    }
}

/** Short message shown at the bottom of the screen, as a dark pill. */
@Composable
fun BoxScope.MessageBanner(message: String?, onDismiss: () -> Unit) {
    AnimatedVisibility(message != null, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier.padding(PaddingValues(start = 24.dp, end = 24.dp, bottom = 32.dp)).widthIn(max = 420.dp)
                .shadow(8.dp, RoundedCornerShape(18.dp)).background(Flick.Ink, RoundedCornerShape(18.dp))
                .clickable(onClick = onDismiss).padding(horizontal = 18.dp, vertical = 14.dp)
                .testTag("message"),
        ) { Text(message.orEmpty(), style = FlickType.Small, color = Color.White) }
    }
}

/** Grid of two columns, like the "Friends grid" frame. */
@Composable
fun <T> TwoColumnGrid(items: List<T>, modifier: Modifier = Modifier, rowGap: Dp = 16.dp, cell: @Composable (T, Modifier) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(rowGap)) {
        items.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { cell(it, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Pill-shaped switch of the settings screen (47 x 22 track, 23 dp maroon thumb). */
@Composable
fun FlickSwitch(checked: Boolean, onChange: (Boolean) -> Unit, label: String, enabled: Boolean = true) {
    Box(
        Modifier.width(48.dp).height(23.dp).alpha(if (enabled) 1f else 0.5f).clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Switch) { onChange(!checked) }
            .semantics { contentDescription = label },
    ) {
        Box(Modifier.align(Alignment.Center).width(47.dp).height(22.dp)
            .background(if (checked) Flick.Like else Flick.ToggleTrack, CircleShape))
        Box(Modifier.align(if (checked) Alignment.CenterEnd else Alignment.CenterStart).size(23.dp)
            .background(if (checked) Flick.Maroon else Color(0xFF8E8E8E), CircleShape))
    }
}

/** Confirmation dialog on the cream background, with a Bebas title. */
@Composable
fun FlickDialog(title: String, onDismiss: () -> Unit, confirm: String, onConfirm: () -> Unit, dismiss: String = "Cancel",
                confirmEnabled: Boolean = true, content: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Flick.Cream, shape = RoundedCornerShape(24.dp),
        title = { Text(title.uppercase(), style = FlickType.PageTitle.copy(fontSize = 32.sp, lineHeight = 36.sp), color = Flick.Brick) },
        text = content,
        confirmButton = { TextButton(onClick = onConfirm, enabled = confirmEnabled) { Text(confirm, style = FlickType.Button, color = Flick.Brick) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismiss, style = FlickType.Button, color = Flick.Muted) } },
    )
}
