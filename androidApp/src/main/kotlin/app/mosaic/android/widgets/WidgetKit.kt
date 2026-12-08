package app.mosaic.android.widgets

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.mosaic.android.MainActivity
import app.mosaic.android.MosaicApp
import app.mosaic.core.AppData
import app.mosaic.core.Days
import app.mosaic.core.Metric
import app.mosaic.core.ThemeMode
import app.mosaic.core.daysBetween
import app.mosaic.core.level
import app.mosaic.core.minusDays
import app.mosaic.core.plusDays
import app.mosaic.core.weekStart
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

// ---------------- palette ----------------

internal data class WColors(
    val dark: Boolean,
    val bg: Color, val raised: Color, val text: Color, val dim: Color, val faint: Color,
    val accent: Color, val onAccent: Color, val water: Color, val habits: Color, val food: Color,
    val sleep: Color, val weight: Color, val activity: Color, val bad: Color,
) {
    /** A soft tinted surface, e.g. behind a water button. */
    fun tint(hue: Color, amount: Float = 0.16f) = lerp(bg, hue, amount)

    fun heat(hue: Color, lv: Int): Color = when (lv) {
        0 -> raised
        1 -> lerp(raised, hue, 0.30f)
        2 -> lerp(raised, hue, 0.52f)
        3 -> lerp(raised, hue, 0.76f)
        else -> hue
    }
}

internal fun colors(context: Context, data: AppData): WColors {
    val dark = when (data.prefs.theme) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }
    val raw = Color(data.prefs.accent)
    return if (dark) WColors(
        true, Color(0xFF0E0E10), Color(0xFF1F1F23), Color(0xFFF4F4F2), Color(0x99F4F4F2), Color(0x52F4F4F2),
        raw, if (raw.lum() > 0.5f) Color.Black else Color.White,
        Color(0xFF5AB8FF), Color(0xFF5FD38D), Color(0xFFFFB547), Color(0xFF8C8CFF), Color(0xFF4FD1C5), Color(0xFFFF6B9A), Color(0xFFFF6B6B),
    ) else {
        val a = if (raw.lum() > 0.7f) lerp(raw, Color.Black, 0.45f) else raw
        WColors(
            false, Color(0xFFFFFFFF), Color(0xFFEFEFEC), Color(0xFF111112), Color(0x94111112), Color(0x4D111112),
            a, if (a.lum() > 0.5f) Color.Black else Color.White,
            Color(0xFF2F8FDB), Color(0xFF2FA866), Color(0xFFD98A12), Color(0xFF6060E0), Color(0xFF1FA99C), Color(0xFFE0457A), Color(0xFFE04848),
        )
    }
}

private fun Color.lum() = 0.2126f * red + 0.7152f * green + 0.0722f * blue

internal fun cp(c: Color) = ColorProvider(c)

internal fun ts(c: Color, size: TextUnit, weight: FontWeight = FontWeight.Normal, strike: Boolean = false) =
    TextStyle(color = cp(c), fontSize = size, fontWeight = weight, textDecoration = if (strike) TextDecoration.LineThrough else null)

internal fun openApp(context: Context, link: String) = actionStartActivity(
    Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_LINK, link)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
)

internal val PAD = 16.dp

@Composable
internal fun Frame(c: WColors, link: String?, pad: Dp = PAD, content: @Composable () -> Unit) {
    val context = LocalContext.current
    var m = GlanceModifier.fillMaxSize().background(cp(c.bg)).cornerRadius(26.dp).padding(pad)
    if (link != null) m = m.clickable(openApp(context, link))
    Box(m) { content() }
}

/** Reads the live store inside the widget session so it re-renders on every change. */
@Composable
internal fun rememberData(context: Context): AppData {
    val data by MosaicApp.store(context).data.collectAsState()
    return data
}

// ---------------- Mumbrane Sans in bitmaps ----------------
// Glance text can only use system fonts, so the numbers people read first are drawn
// into bitmaps with the app's own typeface.

internal object WFonts {
    private var cache: Map<Int, Typeface>? = null
    fun get(context: Context, weight: Int): Typeface {
        val m = cache ?: run {
            fun load(name: String) = runCatching {
                Typeface.createFromAsset(context.assets, "composeResources/app.mosaic.ui.resources/font/$name.ttf")
            }.getOrDefault(Typeface.DEFAULT)
            mapOf(400 to load("mumbrane_sans_regular"), 500 to load("mumbrane_sans_medium"), 600 to load("mumbrane_sans_semibold"))
                .also { cache = it }
        }
        return m[weight] ?: m.getValue(500)
    }
}

internal fun Context.px(dp: Float) = dp * resources.displayMetrics.density

internal fun textPaint(context: Context, sizeSp: Float, color: Color, weight: Int = 600, tracking: Float = -0.03f) =
    Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = WFonts.get(context, weight)
        textSize = context.px(sizeSp)
        this.color = color.toArgb()
        letterSpacing = tracking
    }

internal class TextBitmap(val bitmap: Bitmap, val widthDp: Dp, val heightDp: Dp)

/** A single line of Mumbrane Sans, trimmed to its ink height so it lines up with Glance text. */
internal fun textBitmap(context: Context, text: String, sizeSp: Float, color: Color, weight: Int = 600): TextBitmap {
    val p = textPaint(context, sizeSp, color, weight)
    val fm = p.fontMetrics
    val w = max(1, kotlin.math.ceil(p.measureText(text).toDouble()).toInt() + 2)
    val h = max(1, kotlin.math.ceil((fm.descent - fm.ascent).toDouble()).toInt())
    val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    Canvas(b).drawText(text, 1f, -fm.ascent, p)
    val d = context.resources.displayMetrics.density
    return TextBitmap(b, (w / d).dp, (h / d).dp)
}

@Composable
internal fun BigText(text: String, sizeSp: Float, color: Color, weight: Int = 600, description: String = text) {
    val context = LocalContext.current
    val t = textBitmap(context, text, sizeSp, color, weight)
    Image(ImageProvider(t.bitmap), description, GlanceModifier.size(t.widthDp, t.heightDp))
}

// ---------------- shapes ----------------

internal fun barBitmap(context: Context, widthDp: Float, heightDp: Float, progress: Float, color: Color, track: Color, marker: Float? = null, markerColor: Color = Color.White): Bitmap {
    val w = context.px(widthDp).toInt().coerceAtLeast(2)
    val h = context.px(heightDp).toInt().coerceAtLeast(2)
    val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val cv = Canvas(b)
    val r = h / 2f
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = track.toArgb(); cv.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, p)
    val pw = (w * progress.coerceIn(0f, 1f))
    if (pw > 0f) { p.color = color.toArgb(); cv.drawRoundRect(RectF(0f, 0f, max(pw, h.toFloat()), h.toFloat()), r, r, p) }
    if (marker != null && marker in 0.02f..0.98f) {
        p.color = markerColor.toArgb()
        val x = w * marker
        val mw = context.px(2f)
        cv.drawRoundRect(RectF(x - mw / 2, 0f, x + mw / 2, h.toFloat()), mw / 2, mw / 2, p)
    }
    return b
}

/** Progress ring with a Mumbrane number in the middle. */
internal fun ringBitmap(
    context: Context, sizeDp: Float, strokeDp: Float, progress: Float, color: Color, track: Color,
    big: String? = null, small: String? = null, textColor: Color = Color.White, dimColor: Color = Color.Gray,
): Bitmap {
    val s = context.px(sizeDp).toInt().coerceAtLeast(4)
    val st = context.px(strokeDp)
    val b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
    val cv = Canvas(b)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = st; strokeCap = Paint.Cap.ROUND }
    val r = RectF(st / 2, st / 2, s - st / 2, s - st / 2)
    p.color = track.toArgb(); cv.drawArc(r, 0f, 360f, false, p)
    if (progress > 0.001f) { p.color = color.toArgb(); cv.drawArc(r, -90f, 360f * progress.coerceIn(0f, 1f), false, p) }
    if (big != null) {
        val bigSp = sizeDp * if (small != null) 0.27f else 0.3f
        val tp = textPaint(context, bigSp, textColor, 600).apply { textAlign = Paint.Align.CENTER }
        val sp = textPaint(context, sizeDp * 0.12f, dimColor, 500, 0f).apply { textAlign = Paint.Align.CENTER }
        val bigH = -tp.fontMetrics.ascent * 0.72f
        val gap = context.px(sizeDp * 0.03f)
        val smallH = if (small != null) -sp.fontMetrics.ascent * 0.72f else 0f
        val total = bigH + if (small != null) gap + smallH else 0f
        val top = s / 2f - total / 2f
        cv.drawText(big, s / 2f, top + bigH, tp)
        if (small != null) cv.drawText(small, s / 2f, top + bigH + gap + smallH, sp)
    }
    return b
}

// ---------------- mosaic grid ----------------

internal class GridSpec(val weeks: Int, val history: Int)

/**
 * The contribution graph, sized to the space it's given. Cells shrink (down to a
 * floor) so as much of your history as possible fits, then the newest weeks win.
 */
internal fun mosaicBitmap(context: Context, days: Days, c: WColors, widthDp: Float, heightDp: Float, monday: Boolean, labels: Boolean): Pair<Bitmap, GridSpec> {
    val d = context.resources.displayMetrics.density
    val w = (widthDp * d).coerceAtLeast(10f)
    val h = (heightDp * d).coerceAtLeast(10f)
    val left = if (labels) 16 * d else 0f
    val top = if (labels) 14 * d else 0f
    val gw = w - left
    val gh = h - top
    val g = 0.24f
    val today = days.today
    val thisWeek = today.weekStart(monday)
    val history = (daysBetween(days.firstDay.weekStart(monday), thisWeek).size - 1) / 7 + 1

    var cell = min(gh / (7 + 6 * g), 15 * d)
    var weeks = floor((gw + cell * g) / (cell * (1 + g))).toInt().coerceAtLeast(1)
    if (history > weeks) {
        // Shrink to show the whole history, but never below a legible size.
        val fit = gw / (history + (history - 1) * g)
        cell = max(fit, 5.5f * d).coerceAtMost(cell)
        weeks = floor((gw + cell * g) / (cell * (1 + g))).toInt().coerceAtLeast(1)
    }
    val gap = cell * g
    val step = cell + gap
    val bw = (left + weeks * step - gap).toInt().coerceAtLeast(1)
    val bh = (top + 7 * step - gap).toInt().coerceAtLeast(1)
    val b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
    val cv = Canvas(b)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val start = thisWeek.minusDays((weeks - 1) * 7)
    val rad = cell * 0.26f

    for (col in 0 until weeks) for (row in 0..6) {
        val day = start.plusDays(col * 7 + row)
        if (day > today) continue
        val before = day < days.firstDay
        p.style = Paint.Style.FILL
        p.color = (if (before) c.raised.copy(alpha = 0.55f) else c.heat(c.accent, level(days.value(Metric.Overall, day)))).toArgb()
        val x = left + col * step
        val y = top + row * step
        cv.drawRoundRect(RectF(x, y, x + cell, y + cell), rad, rad, p)
        if (day == today) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = max(1.2f * d, cell * 0.12f)
            p.color = c.text.copy(alpha = 0.85f).toArgb()
            val i = p.strokeWidth / 2
            cv.drawRoundRect(RectF(x + i, y + i, x + cell - i, y + cell - i), rad, rad, p)
        }
    }
    if (labels) {
        val lp = textPaint(context, 9.5f, c.faint, 500, 0f)
        val names = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        var lastEnd = -1f
        var prevMonth = -1
        for (col in 0 until weeks) {
            val first = start.plusDays(col * 7)
            val m = first.month.ordinal
            if (m != prevMonth) {
                val x = left + col * step
                val label = names[m]
                if (x > lastEnd + 4 * d && x + lp.measureText(label) <= bw) {
                    cv.drawText(label, x, top - 4 * d, lp)
                    lastEnd = x + lp.measureText(label)
                }
                prevMonth = m
            }
        }
        val rowsLabels = if (monday) mapOf(0 to "M", 2 to "W", 4 to "F") else mapOf(1 to "M", 3 to "W", 5 to "F")
        rowsLabels.forEach { (row, l) ->
            val y = top + row * step + cell / 2 - (lp.fontMetrics.ascent + lp.fontMetrics.descent) / 2
            cv.drawText(l, 0f, y, lp)
        }
    }
    return b to GridSpec(weeks, history)
}

// ---------------- weight chart ----------------

internal fun weightChartBitmap(
    context: Context, values: List<Double?>, trend: List<Double?>, goal: Double?, c: WColors, widthDp: Float, heightDp: Float,
): Bitmap {
    val d = context.resources.displayMetrics.density
    val w = (widthDp * d).toInt().coerceAtLeast(10)
    val h = (heightDp * d).toInt().coerceAtLeast(10)
    val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val cv = Canvas(b)
    val logged = (values + trend).filterNotNull()
    val lp = textPaint(context, 9.5f, c.faint, 500, 0f)
    if (logged.isEmpty()) {
        lp.textAlign = Paint.Align.CENTER
        lp.textSize = 11 * d
        cv.drawText("Log a weigh-in to start your trend", w / 2f, h / 2f, lp)
        return b
    }
    // Only pull the goal into view when it's close enough not to flatten the line.
    val showGoal = goal != null && kotlin.math.abs(goal - logged.average()) < 6
    val all = logged + listOfNotNull(goal.takeIf { showGoal })
    var lo = all.min()
    var hi = all.max()
    if (hi - lo < 1.0) { val m = (hi + lo) / 2; lo = m - 0.5; hi = m + 0.5 }
    val padT = 6 * d
    val padB = 4 * d
    val labelW = 30 * d
    val plotW = w - labelW
    val n = max(2, values.size)
    fun x(i: Int) = 4 * d + i * (plotW - 8 * d) / (n - 1)
    fun y(v: Double) = (padT + (1 - (v - lo) / (hi - lo)) * (h - padT - padB)).toFloat()

    // min / max labels on the right
    lp.textAlign = Paint.Align.RIGHT
    cv.drawText(app.mosaic.core.num1(hi), w.toFloat(), padT + 8 * d, lp)
    cv.drawText(app.mosaic.core.num1(lo), w.toFloat(), h - padB, lp)

    if (showGoal) {
        val gy = y(goal!!)
        val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = c.habits.copy(alpha = 0.7f).toArgb(); style = Paint.Style.STROKE; strokeWidth = 1.3f * d
            pathEffect = DashPathEffect(floatArrayOf(4 * d, 4 * d), 0f)
        }
        cv.drawLine(4 * d, gy, plotW, gy, gp)
        val tp = textPaint(context, 9.5f, c.habits, 600, 0f).apply { textAlign = Paint.Align.RIGHT }
        cv.drawText("goal", w.toFloat(), gy + 3.5f * d, tp)
    }

    val pts = trend.mapIndexedNotNull { i, v -> v?.let { x(i) to y(it) } }
    if (pts.size >= 2) {
        val line = Path()
        pts.forEachIndexed { i, (px, py) -> if (i == 0) line.moveTo(px, py) else line.lineTo(px, py) }
        val area = Path(line).apply { lineTo(pts.last().first, h.toFloat()); lineTo(pts.first().first, h.toFloat()); close() }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), c.weight.copy(alpha = 0.32f).toArgb(), c.weight.copy(alpha = 0f).toArgb(), Shader.TileMode.CLAMP)
        }
        cv.drawPath(area, fill)
        cv.drawPath(line, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = c.weight.toArgb(); style = Paint.Style.STROKE; strokeWidth = 2.4f * d
            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        })
    }
    val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.weight.copy(alpha = 0.45f).toArgb() }
    values.forEachIndexed { i, v -> if (v != null) cv.drawCircle(x(i), y(v), 2.2f * d, dot) }
    // Emphasise the latest reading.
    values.indexOfLast { it != null }.takeIf { it >= 0 }?.let { i ->
        val px = x(i); val py = y(values[i]!!)
        cv.drawCircle(px, py, 5f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.bg.toArgb() })
        cv.drawCircle(px, py, 3.6f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.weight.toArgb() })
    }
    return b
}
