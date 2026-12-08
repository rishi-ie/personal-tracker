package app.mosaic.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.mosaic.ui.theme.M
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// ---------- haptics ----------

class Haptics(private val enabled: Boolean, private val perform: (HapticFeedbackType) -> Unit) {
    fun tick() = go(HapticFeedbackType.SegmentTick)
    fun toggle(on: Boolean) = go(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
    fun confirm() = go(HapticFeedbackType.Confirm)
    fun long() = go(HapticFeedbackType.LongPress)
    private fun go(t: HapticFeedbackType) { if (enabled) perform(t) }
}

@Composable
fun rememberHaptics(enabled: Boolean = LocalHapticsEnabled.current): Haptics {
    val h = LocalHapticFeedback.current
    return remember(enabled, h) { Haptics(enabled) { h.performHapticFeedback(it) } }
}

val LocalHapticsEnabled = androidx.compose.runtime.staticCompositionLocalOf { true }

// ---------- surfaces ----------

/** Scales slightly while pressed: every tappable surface feels physical. */
@Composable
fun Modifier.pressable(
    onClick: (() -> Unit)?,
    onLongClick: (() -> Unit)? = null,
    scale: Float = 0.97f,
): Modifier {
    if (onClick == null && onLongClick == null) return this
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val motion = M.motion
    val s by animateFloatAsState(if (pressed && motion) scale else 1f, spring(dampingRatio = 0.6f, stiffness = 600f))
    return this
        .graphicsLayer { scaleX = s; scaleY = s }
        .combinedClickable(interactionSource = src, indication = null, onClick = { onClick?.invoke() }, onLongClick = onLongClick)
}

@Composable
fun MCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    padding: Dp = 16.dp,
    color: Color = M.c.card,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .pressable(onClick, onLongClick)
            .clip(RoundedCornerShape(24.dp))
            .background(color)
            .padding(padding),
        content = content,
    )
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 26.dp, bottom = 10.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = M.t.headline, color = M.c.text, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            Text(action, style = M.t.label, color = M.c.dim, modifier = Modifier.pressable(onAction).padding(4.dp))
        }
    }
}

@Composable
fun Caption(text: String, modifier: Modifier = Modifier, color: Color = M.c.dim) =
    Text(text, style = M.t.caption, color = color, modifier = modifier, maxLines = 2, overflow = TextOverflow.Ellipsis)

// ---------- data visuals ----------

@Composable
fun Ring(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    stroke: Dp = 7.dp,
    track: Color = M.c.raised,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val motion = M.motion
    val p by animateFloatAsState(
        progress.coerceIn(0f, 1f),
        if (motion) spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow) else tween(0),
    )
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val inset = w / 2
            val arcSize = Size(this.size.width - w, this.size.height - w)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
            if (p > 0f) drawArc(color, -90f, 360f * p, false, Offset(inset, inset), arcSize, style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

@Composable
fun Bar(progress: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 6.dp) {
    val motion = M.motion
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), if (motion) spring(0.8f, Spring.StiffnessLow) else tween(0))
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(M.c.raised)) {
        Box(Modifier.fillMaxWidth(p).height(height).clip(CircleShape).background(color))
    }
}

/** A number that rolls to its new value instead of jumping. */
@Composable
fun AnimatedNumber(value: Double, format: (Double) -> String, style: TextStyle, color: Color = M.c.text, modifier: Modifier = Modifier) {
    val motion = M.motion
    val v by animateFloatAsState(value.toFloat(), if (motion) spring(dampingRatio = 1f, stiffness = 120f) else tween(0))
    Text(format(v.toDouble()), style = style, color = color, modifier = modifier, maxLines = 1)
}

// ---------- controls ----------

@Composable
fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    color: Color = M.c.text,
    icon: Ic? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(if (selected) color else M.c.raised)
    val fg by animateColorAsState(if (selected) (if (color == M.c.text) M.c.bg else Color.Black) else M.c.text)
    Row(
        modifier.pressable(onClick, onLongClick, 0.94f).clip(CircleShape).background(bg).heightIn(min = 38.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, tint = fg, size = 16.dp); Spacer(Modifier.width(6.dp)) }
        Text(text, style = M.t.label, color = fg, maxLines = 1)
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color = M.c.accent, onClick: () -> Unit) {
    val h = rememberHaptics()
    Box(
        modifier.fillMaxWidth().pressable(if (enabled) ({ h.confirm(); onClick() }) else null).clip(CircleShape)
            .background(if (enabled) color else M.c.raised).height(54.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = M.t.headline, color = if (enabled) (if (color == M.c.accent) M.c.onAccent else Color.Black) else M.c.faint)
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, color: Color = M.c.text, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().pressable(onClick).clip(CircleShape).border(1.dp, M.c.line, CircleShape).height(50.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = M.t.label, color = color) }
}

@Composable
fun IconButton(icon: Ic, modifier: Modifier = Modifier, tint: Color = M.c.text, bg: Color = M.c.raised, size: Dp = 40.dp, onClick: () -> Unit) {
    Box(modifier.size(size).pressable(onClick, scale = 0.9f).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, tint = tint, size = size * 0.5f)
    }
}

@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    val h = rememberHaptics()
    Row(modifier.fillMaxWidth().clip(CircleShape).background(M.c.raised).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { (value, label) ->
            val sel = value == selected
            val bg by animateColorAsState(if (sel) M.c.card else Color.Transparent)
            Box(
                Modifier.weight(1f).clip(CircleShape).background(bg).clickable { h.tick(); onSelect(value) }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label, style = M.t.label, color = if (sel) M.c.text else M.c.dim, maxLines = 1) }
        }
    }
}

@Composable
fun Toggle(checked: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    val h = rememberHaptics()
    val motion = M.motion
    val x by animateFloatAsState(if (checked) 1f else 0f, if (motion) spring(0.6f, 500f) else tween(0))
    val bg by animateColorAsState(if (checked) M.c.accent else M.c.raised)
    Box(
        modifier.size(52.dp, 32.dp).clip(CircleShape).background(bg).clickable { h.toggle(!checked); onChange(!checked) }.padding(4.dp),
    ) {
        Box(Modifier.offset(x = (20 * x).dp).size(24.dp).clip(CircleShape).background(if (checked) M.c.onAccent else M.c.dim))
    }
}

@Composable
fun SettingRow(title: String, modifier: Modifier = Modifier, subtitle: String? = null, onClick: (() -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().pressable(onClick, scale = 0.99f).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = M.t.body, color = M.c.text)
            if (subtitle != null) Caption(subtitle)
        }
        trailing()
        if (onClick != null) Icon(Ic.Chevron, tint = M.c.faint, size = 18.dp)
    }
}

@Composable
fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(M.c.card), content = content)
}

@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    numeric: Boolean = false,
    style: TextStyle = M.t.body,
    suffix: String? = null,
    onDone: (() -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(M.c.raised).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, style = style, color = M.c.faint)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                textStyle = style.copy(color = M.c.text),
                singleLine = true,
                cursorBrush = SolidColor(M.c.accent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (suffix != null) Text(suffix, style = M.t.label, color = M.c.dim)
    }
}

/** Swipe right to complete, left to delete. Snaps back unless dragged past a third of the width. */
@Composable
fun SwipeRow(
    modifier: Modifier = Modifier,
    onSwipeRight: (() -> Unit)? = null,
    onSwipeLeft: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val h = rememberHaptics()
    Box(modifier) {
        val x = offset.value
        if (x != 0f) {
            Row(Modifier.matchParentSize().clip(RoundedCornerShape(18.dp)).background(if (x > 0) M.c.habits else M.c.bad).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                if (x > 0) Icon(Ic.Check, tint = Color.Black) else { Spacer(Modifier.weight(1f)); Icon(Ic.Trash, tint = Color.Black) }
            }
        }
        Box(
            Modifier.offset { IntOffset(offset.value.roundToInt(), 0) }.pointerInput(Unit) {
                val threshold = size.width / 3f
                var crossed = false
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val v = offset.value
                        scope.launch {
                            when {
                                v > threshold && onSwipeRight != null -> { offset.animateTo(0f, spring(0.8f)); onSwipeRight() }
                                v < -threshold && onSwipeLeft != null -> { offset.animateTo(-size.width.toFloat(), tween(160)); onSwipeLeft(); offset.snapTo(0f) }
                                else -> offset.animateTo(0f, spring(0.6f))
                            }
                        }
                        crossed = false
                    },
                    onDragCancel = { scope.launch { offset.animateTo(0f) } },
                ) { _, d ->
                    val next = offset.value + d
                    val allowed = when {
                        next > 0 && onSwipeRight == null -> 0f
                        next < 0 && onSwipeLeft == null -> 0f
                        else -> next
                    }
                    scope.launch { offset.snapTo(allowed) }
                    val past = kotlin.math.abs(allowed) > threshold
                    if (past != crossed) { crossed = past; if (past) h.tick() }
                }
            },
        ) { content() }
    }
}

@Composable
fun Dots(count: Int, filled: Int, color: Color, modifier: Modifier = Modifier, size: Dp = 7.dp, onPick: ((Int) -> Unit)? = null) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(if (onPick != null) 10.dp else 4.dp)) {
        repeat(count) { i ->
            Box(
                Modifier.size(size).clip(CircleShape).background(if (i < filled) color else M.c.raised)
                    .then(if (onPick != null) Modifier.clickable { onPick(i + 1) } else Modifier),
            )
        }
    }
}

@Composable
fun Stepper(value: String, onMinus: () -> Unit, onPlus: () -> Unit, modifier: Modifier = Modifier, style: TextStyle = M.t.number) {
    val h = rememberHaptics()
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(Ic.Minus, size = 48.dp) { h.tick(); onMinus() }
        Text(value, style = style, color = M.c.text, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        IconButton(Ic.Plus, size = 48.dp) { h.tick(); onPlus() }
    }
}

@Composable
fun EmptyNote(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    MCard(modifier.fillMaxWidth(), onClick = onAction) {
        Text(text, style = M.t.body, color = M.c.dim)
        if (action != null) { Spacer(Modifier.height(8.dp)); Text(action, style = M.t.label, color = M.c.accent) }
    }
}
