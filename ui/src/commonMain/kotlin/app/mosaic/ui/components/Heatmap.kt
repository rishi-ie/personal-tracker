package app.mosaic.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.mosaic.core.level
import app.mosaic.core.plusDays
import app.mosaic.core.minusDays
import app.mosaic.core.weekStart
import app.mosaic.ui.theme.M
import kotlinx.datetime.LocalDate

/**
 * GitHub-style contribution grid: one column per week, newest week on the right.
 * Drawn on a single Canvas so a multi-year history stays smooth to scroll.
 */
@Composable
fun Heatmap(
    from: LocalDate,
    to: LocalDate,
    value: (LocalDate) -> Double?,
    hue: Color,
    modifier: Modifier = Modifier,
    cell: Dp = 13.dp,
    gap: Dp = 3.dp,
    weekStartsMonday: Boolean = true,
    showMonths: Boolean = true,
    showWeekdays: Boolean = true,
    selected: LocalDate? = null,
    animateKey: Any? = null,
    onCell: ((LocalDate) -> Unit)? = null,
) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxWidth()) {
        val density0 = LocalDensity.current
        val labelW = if (showWeekdays) 22.dp else 0.dp
        val fit = with(density0) { ((maxWidth - labelW + gap).toPx() / (cell + gap).toPx()).toInt() }.coerceAtLeast(1)
        val lastWeek = to.weekStart(weekStartsMonday)
        val earliest = lastWeek.minusDays((fit - 1) * 7)
        HeatmapGrid(minOf(from, earliest), from, to, value, hue, cell, gap, weekStartsMonday, showMonths, showWeekdays, selected, animateKey, onCell)
    }
}

@Composable
private fun HeatmapGrid(
    gridFrom: LocalDate,
    from: LocalDate,
    to: LocalDate,
    value: (LocalDate) -> Double?,
    hue: Color,
    cell: Dp,
    gap: Dp,
    weekStartsMonday: Boolean,
    showMonths: Boolean,
    showWeekdays: Boolean,
    selected: LocalDate?,
    animateKey: Any?,
    onCell: ((LocalDate) -> Unit)?,
) {
    val modifier = Modifier
    val c = M.c
    val start = gridFrom.weekStart(weekStartsMonday)
    val end = to.weekStart(weekStartsMonday)
    var weeks = 0
    run { var w = start; while (w <= end) { weeks++; w = w.plusDays(7) } }
    val levels = remember(from, to, value, animateKey) {
        IntArray(weeks * 7) { i ->
            val d = start.plusDays(i)
            if (d > to) -1 else if (d < from) 0 else level(value(d))
        }
    }
    val motion = M.motion
    val reveal = remember(animateKey) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(animateKey) {
        if (motion) { reveal.snapTo(0f); reveal.animateTo(1f, tween(650)) } else reveal.snapTo(1f)
    }
    val density = LocalDensity.current
    val cellPx = with(density) { cell.toPx() }
    val gapPx = with(density) { gap.toPx() }
    val step = cellPx + gapPx
    val labelH = if (showMonths) 18.dp else 0.dp
    val labelHPx = with(density) { labelH.toPx() }
    val measurer = rememberTextMeasurer()
    val capStyle = M.t.caption.copy(color = c.faint)
    val scroll = rememberScrollState(Int.MAX_VALUE)

    Row(modifier.fillMaxWidth()) {
        if (showWeekdays) {
            Column(Modifier.width(22.dp).padding(top = labelH)) {
                val names = if (weekStartsMonday) listOf("M", "", "W", "", "F", "", "") else listOf("", "M", "", "W", "", "F", "")
                names.forEach { n ->
                    Box(Modifier.height(cell + gap), contentAlignment = Alignment.CenterStart) { Text(n, style = capStyle) }
                }
            }
        }
        Box(Modifier.weight(1f).horizontalScroll(scroll)) {
            val width = with(density) { (step * weeks - gapPx).toDp() }
            val height = labelH + (cell + gap) * 7
            Canvas(
                Modifier.size(width, height).pointerInput(start, weeks, onCell) {
                    if (onCell != null) detectTapGestures { pos ->
                        val col = (pos.x / step).toInt()
                        val row = ((pos.y - labelHPx) / step).toInt()
                        if (col in 0 until weeks && row in 0..6) {
                            val d = start.plusDays(col * 7 + row)
                            if (d <= to) onCell(d)
                        }
                    }
                },
            ) {
                val r = CornerRadius(cellPx * 0.24f)
                var lastMonth = -1
                for (col in 0 until weeks) {
                    val colAlpha = ((reveal.value * (weeks + 8)) - col).coerceIn(0f, 1f)
                    if (showMonths) {
                        val first = start.plusDays(col * 7)
                        val m = first.month.ordinal
                        if (m != lastMonth && col < weeks - 1) {
                            if (lastMonth != -1 || first.day <= 7) {
                                drawText(measurer, first.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }, Offset(col * step, 0f), capStyle)
                            }
                            lastMonth = m
                        }
                    }
                    for (row in 0..6) {
                        val lv = levels[col * 7 + row]
                        if (lv < 0) continue
                        val color = c.heat(hue, lv)
                        drawRoundRect(color.copy(alpha = color.alpha * colAlpha), Offset(col * step, labelHPx + row * step), Size(cellPx, cellPx), r)
                        if (selected != null && start.plusDays(col * 7 + row) == selected) {
                            drawRoundRect(c.text, Offset(col * step - 1.5f, labelHPx + row * step - 1.5f), Size(cellPx + 3f, cellPx + 3f), r,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f * density.density))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HeatLegend(hue: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Caption("Less", color = M.c.faint)
        Spacer(Modifier.width(2.dp))
        (0..4).forEach { Box(Modifier.size(11.dp).clip(RoundedCornerShape(3.dp)).background(M.c.heat(hue, it))) }
        Spacer(Modifier.width(2.dp))
        Caption("More", color = M.c.faint)
    }
}
