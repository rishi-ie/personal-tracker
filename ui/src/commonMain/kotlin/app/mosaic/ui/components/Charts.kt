package app.mosaic.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.mosaic.ui.theme.M
import kotlin.math.max
import kotlin.math.min

/** Bars per day with an optional dashed goal line. */
@Composable
fun BarChart(values: List<Double?>, color: Color, modifier: Modifier = Modifier, goal: Double? = null, height: Dp = 160.dp, key: Any? = null) {
    val c = M.c
    val grow = remember(key) { Animatable(0f) }
    val motion = M.motion
    LaunchedEffect(key) { if (motion) grow.animateTo(1f, spring(0.8f, 180f)) else grow.snapTo(1f) }
    val maxV = max(values.filterNotNull().maxOrNull() ?: 0.0, goal ?: 0.0).takeIf { it > 0 } ?: 1.0
    Canvas(modifier.fillMaxWidth().height(height)) {
        val n = values.size.coerceAtLeast(1)
        val slot = size.width / n
        val bw = (slot * 0.62f).coerceAtMost(28.dp.toPx()).coerceAtLeast(1.5f)
        val r = CornerRadius(min(bw / 2, 6.dp.toPx()))
        values.forEachIndexed { i, v ->
            val x = i * slot + (slot - bw) / 2
            drawRoundRect(c.raised, Offset(x, 0f), Size(bw, size.height), r)
            if (v != null && v > 0) {
                val h = (v / maxV).toFloat() * size.height * grow.value
                val hit = goal != null && v >= goal
                drawRoundRect(if (hit || goal == null) color else color.copy(alpha = 0.55f), Offset(x, size.height - h), Size(bw, h), r)
            }
        }
        if (goal != null) {
            val y = size.height - (goal / maxV).toFloat() * size.height
            drawLine(c.text.copy(alpha = 0.5f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())))
        }
    }
}

/** Daily dots, a smoothed trend line and an optional goal line (weight). */
@Composable
fun TrendChart(values: List<Double?>, trend: List<Double?>, color: Color, modifier: Modifier = Modifier, goal: Double? = null, height: Dp = 180.dp, unit: String = "", key: Any? = null) {
    val c = M.c
    val measurer = rememberTextMeasurer()
    val cap = M.t.caption.copy(color = c.faint)
    val draw = remember(key) { Animatable(0f) }
    val motion = M.motion
    LaunchedEffect(key) { if (motion) draw.animateTo(1f, spring(1f, 90f)) else draw.snapTo(1f) }
    val all = (values + trend + listOfNotNull(goal)).filterNotNull()
    if (all.isEmpty()) return
    val lo = (all.min() - 0.6)
    val hi = (all.max() + 0.6)
    Canvas(modifier.fillMaxWidth().height(height)) {
        val n = values.size.coerceAtLeast(2)
        fun x(i: Int) = i * size.width / (n - 1)
        fun y(v: Double) = (size.height - ((v - lo) / (hi - lo)) * size.height).toFloat()
        // labels
        drawText(measurer, "${fmt1(hi - 0.6)}$unit", Offset(0f, 0f), cap)
        drawText(measurer, "${fmt1(lo + 0.6)}$unit", Offset(0f, size.height - 16.dp.toPx()), cap)
        if (goal != null) {
            drawLine(c.text.copy(alpha = 0.45f), Offset(0f, y(goal)), Offset(size.width, y(goal)), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())))
        }
        values.forEachIndexed { i, v -> if (v != null) drawCircle(color.copy(alpha = 0.45f), 3.dp.toPx(), Offset(x(i), y(v))) }
        val p = Path()
        var started = false
        val limit = (trend.size * draw.value).toInt()
        trend.forEachIndexed { i, v ->
            if (v == null || i > limit) return@forEachIndexed
            if (!started) { p.moveTo(x(i), y(v)); started = true } else p.lineTo(x(i), y(v))
        }
        drawPath(p, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

fun fmt1(v: Double): String {
    val r = kotlin.math.round(v * 10) / 10.0
    val s = r.toString()
    return if (s.endsWith(".0")) s.dropLast(2) else s
}

fun fmtInt(v: Double): String {
    val n = kotlin.math.round(v).toLong()
    val s = kotlin.math.abs(n).toString()
    val out = StringBuilder()
    s.forEachIndexed { i, ch -> if (i > 0 && (s.length - i) % 3 == 0) out.append(','); out.append(ch) }
    return (if (n < 0) "-" else "") + out
}

fun fmtLitres(ml: Double): String {
    val l = ml / 1000.0
    val r = kotlin.math.round(l * 100) / 100.0
    var s = r.toString()
    if (s.contains('.')) s = s.trimEnd('0').trimEnd('.')
    return s
}
