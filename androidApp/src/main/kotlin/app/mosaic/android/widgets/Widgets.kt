package app.mosaic.android.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import app.mosaic.android.MosaicApp
import app.mosaic.core.Days
import app.mosaic.core.GoalDir
import app.mosaic.core.GoalKind
import app.mosaic.core.GoalProgress
import app.mosaic.core.HabitKind
import app.mosaic.core.Metric
import app.mosaic.core.Now
import app.mosaic.core.addWaterContainer
import app.mosaic.core.formatMinute
import app.mosaic.core.litresText
import app.mosaic.core.minusDays
import app.mosaic.core.num1
import app.mosaic.core.setCheck
import app.mosaic.core.stepGoal
import app.mosaic.core.tapHabit
import kotlin.math.abs
import kotlin.math.roundToInt

object Widgets {
    suspend fun updateAll(context: Context) {
        refreshTrackers(context)
        runCatching { MosaicWidget().updateAll(context) }
        runCatching { ChecklistWidget().updateAll(context) }
        runCatching { SummaryWidget().updateAll(context) }
        runCatching { WeightWidget().updateAll(context) }
    }
}

private val ItemKey = ActionParameters.Key<String>("item")
private val KindKey = ActionParameters.Key<String>("kind")
private val GoalKey = ActionParameters.Key<String>("goal")

private fun pct(v: Double?) = v?.let { "${(it * 100).roundToInt()}%" } ?: "—"

private val WEEKDAY = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val MONTH = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

// =====================================================================
// 2. Mosaic — the whole history graph with streaks and stats
// =====================================================================

class MosaicWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent { MosaicContent() }
}

@Composable
private fun MosaicContent() {
    val context = LocalContext.current
    val data = rememberData(context)
    val c = colors(context, data)
    val days = Days(data)
    val size = LocalSize.current
    val streak = days.overallStreak()
    val score = days.day(days.today).score
    val last30 = (0 until 30).map { days.today.minusDays(it) }.filter { it >= days.firstDay }
    val good30 = last30.count { days.isGood(it) }
    val showStats = size.height.value >= 165
    val showLabels = size.height.value >= 120

    Frame(c, "history") {
        Column(GlanceModifier.fillMaxSize()) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BigText("Mosaic", 16f, c.text)
                Spacer(GlanceModifier.defaultWeight())
                if (!showStats) {
                    Text("${pct(score)} today", style = ts(c.dim, 11.sp))
                    Spacer(GlanceModifier.width(8.dp))
                }
                Box(GlanceModifier.height(24.dp).background(cp(c.tint(c.accent, 0.2f))).cornerRadius(12.dp).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (streak.current > 0) "${streak.current} day streak" else "Start a streak",
                        style = ts(c.accent, 11.sp, FontWeight.Medium),
                    )
                }
            }
            Spacer(GlanceModifier.height(10.dp))
            val gridW = size.width.value - PAD.value * 2
            val gridH = size.height.value - PAD.value * 2 - 34 - (if (showStats) 52 else 0)
            val (bmp, spec) = mosaicBitmap(context, days, c, gridW, gridH.coerceAtLeast(30f), data.prefs.weekStartsMonday, showLabels)
            Image(ImageProvider(bmp), "Your mosaic, ${spec.weeks} weeks", GlanceModifier.fillMaxWidth().defaultWeight())
            if (showStats) {
                Spacer(GlanceModifier.height(12.dp))
                Row(GlanceModifier.fillMaxWidth()) {
                    Stat(c, pct(score), "Today", GlanceModifier.defaultWeight(), c.accent)
                    Stat(c, "${streak.current}", "Streak", GlanceModifier.defaultWeight())
                    Stat(c, "${streak.longest}", "Best", GlanceModifier.defaultWeight())
                    Stat(c, "$good30/${last30.size.coerceAtLeast(1)}", "Good · 30d", GlanceModifier.defaultWeight())
                }
            }
        }
    }
}

@Composable
private fun Stat(c: WColors, value: String, label: String, modifier: GlanceModifier, color: Color = c.text) {
    Column(modifier) {
        BigText(value, 17f, color)
        Text(label, style = ts(c.faint, 10.sp), maxLines = 1)
    }
}

class MosaicWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = MosaicWidget() }

// =====================================================================
// 3. Today — tick habits and checks
// =====================================================================

class ChecklistWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent { ChecklistContent() }
}

class ToggleItemAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ItemKey] ?: return
        val kind = parameters[KindKey] ?: return
        val store = MosaicApp.store(context)
        val today = Now.today()
        store.update { d ->
            when (kind) {
                "habit" -> d.tapHabit(id, today)
                "check" -> {
                    val c = d.checks.firstOrNull { it.id == id } ?: return@update d
                    val cur = d.checkAnswers[today.toString()]?.get(id)
                    // Tap cycles: the good answer -> the other answer -> unanswered.
                    val next = when (cur) { null -> c.desiredYes; c.desiredYes -> !c.desiredYes; else -> null }
                    d.setCheck(id, today, next)
                }
                else -> d
            }
        }
        store.flush()
        Widgets.updateAll(context)
    }
}

private data class Item(
    val id: String, val kind: String, val title: String, val right: String,
    val done: Boolean, val bad: Boolean = false, val progress: Float = 0f, val icon: String = "",
)

@Composable
private fun ChecklistContent() {
    val context = LocalContext.current
    val data = rememberData(context)
    val c = colors(context, data)
    val days = Days(data)
    val today = days.today
    val d = days.day(today)
    val size = LocalSize.current
    val habits = d.habits.map { hp ->
        val h = hp.habit
        val right = when (h.kind) {
            HabitKind.BOOL -> ""
            HabitKind.COUNT -> "${num1(hp.value)}/${num1(h.target)}"
            HabitKind.TIMED -> if (data.timers.containsKey(h.id)) "● timing" else "${num1(hp.value)}/${num1(h.target)}m"
        }
        Item(h.id, "habit", h.name, right, hp.completion >= 1.0, progress = hp.completion.toFloat(), icon = h.icon)
    }
    val checks = d.checks.map { cs ->
        Item(cs.check.id, "check", cs.check.question, cs.answer?.let { if (it) "Yes" else "No" } ?: "", cs.good == true, cs.good == false)
    }
    val all = habits + checks
    val done = all.count { it.done }
    val rows = buildList {
        if (habits.isNotEmpty()) { add(Item("h", "header", "HABITS", "${habits.count { it.done }}/${habits.size}", false)); addAll(habits) }
        if (checks.isNotEmpty()) { add(Item("c", "header", "CHECKS", "${checks.count { it.done }}/${checks.size}", false)); addAll(checks) }
    }
    val progress = if (all.isEmpty()) 0f else done.toFloat() / all.size

    Frame(c, null) {
        Column(GlanceModifier.fillMaxSize()) {
            Row(GlanceModifier.fillMaxWidth().clickable(openApp(context, "today")), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight()) {
                    BigText("Today", 16f, c.text)
                    Text("${WEEKDAY[today.dayOfWeek.ordinal]} ${today.day} ${MONTH[today.month.ordinal]}", style = ts(c.faint, 11.sp))
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    BigText("$done", 22f, if (all.isNotEmpty() && done == all.size) c.habits else c.text)
                    Text(" / ${all.size}", style = ts(c.dim, 12.sp), modifier = GlanceModifier.padding(bottom = 3.dp))
                }
            }
            Spacer(GlanceModifier.height(8.dp))
            Image(
                ImageProvider(barBitmap(context, size.width.value - PAD.value * 2, 5f, progress, c.habits, c.raised)),
                "$done of ${all.size} done", GlanceModifier.fillMaxWidth().height(5.dp),
            )
            Spacer(GlanceModifier.height(4.dp))
            if (rows.isEmpty()) {
                Spacer(GlanceModifier.height(10.dp))
                Text("Nothing planned today. Enjoy it.", style = ts(c.dim, 12.sp))
            } else LazyColumn(GlanceModifier.fillMaxSize()) {
                items(rows, itemId = { (it.kind + it.id).hashCode().toLong() }) { it ->
                    if (it.kind == "header") ChecklistHeader(c, it) else ChecklistRow(c, it)
                }
            }
        }
    }
}

@Composable
private fun ChecklistHeader(c: WColors, it: Item) {
    Row(GlanceModifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(it.title, style = ts(c.faint, 10.sp, FontWeight.Medium), modifier = GlanceModifier.defaultWeight())
        Text(it.right, style = ts(c.faint, 10.sp))
    }
}

@Composable
private fun ChecklistRow(c: WColors, it: Item) {
    val context = LocalContext.current
    Row(
        GlanceModifier.fillMaxWidth().padding(vertical = 4.dp)
            .clickable(actionRunCallback<ToggleItemAction>(actionParametersOf(ItemKey to it.id, KindKey to it.kind))),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(GlanceModifier.size(24.dp), contentAlignment = Alignment.Center) {
            when {
                it.done -> Box(GlanceModifier.size(24.dp).cornerRadius(12.dp).background(cp(c.habits)), contentAlignment = Alignment.Center) {
                    Text("✓", style = ts(Color.Black, 13.sp, FontWeight.Bold))
                }
                it.bad -> Box(GlanceModifier.size(24.dp).cornerRadius(12.dp).background(cp(c.bad)), contentAlignment = Alignment.Center) {
                    Text("✕", style = ts(Color.Black, 12.sp, FontWeight.Bold))
                }
                // Unfinished habits show how far along they are.
                else -> Image(ImageProvider(ringBitmap(context, 24f, 2.4f, it.progress, c.habits, c.faint.copy(alpha = 0.45f))), null, GlanceModifier.size(24.dp))
            }
        }
        Spacer(GlanceModifier.width(10.dp))
        Text(
            (if (it.icon.isNotBlank()) it.icon + "  " else "") + it.title,
            style = ts(if (it.done) c.faint else c.text, 13.sp),
            maxLines = 1, modifier = GlanceModifier.defaultWeight(),
        )
        if (it.right.isNotEmpty()) {
            Spacer(GlanceModifier.width(6.dp))
            Text(it.right, style = ts(if (it.bad) c.bad else if (it.done) c.habits else c.dim, 11.sp, FontWeight.Medium))
        }
    }
}

class ChecklistWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = ChecklistWidget() }

// =====================================================================
// 4. Goals — day score plus every goal, built-in and custom
// =====================================================================

class SummaryWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent { SummaryContent() }
}

class StepGoalAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[GoalKey] ?: return
        val store = MosaicApp.store(context)
        store.update { it.stepGoal(id, Now.today()) }
        store.flush()
        Widgets.updateAll(context)
    }
}

private fun goalHue(c: WColors, g: GoalProgress): Color = when (g.kind) {
    GoalKind.WATER -> c.water
    GoalKind.CALORIES, GoalKind.PROTEIN -> c.food
    GoalKind.SLEEP -> c.sleep
    GoalKind.WEIGHT -> c.weight
    GoalKind.ACTIVITY -> c.activity
    GoalKind.CUSTOM -> c.accent
}

private fun goalLink(g: GoalProgress) = when (g.kind) {
    GoalKind.WATER -> "water"
    GoalKind.CALORIES, GoalKind.PROTEIN -> "food"
    GoalKind.SLEEP -> "sleep"
    GoalKind.WEIGHT -> "weight"
    GoalKind.ACTIVITY -> "activity"
    GoalKind.CUSTOM -> "goals"
}

@Composable
private fun SummaryContent() {
    val context = LocalContext.current
    val data = rememberData(context)
    val c = colors(context, data)
    val days = Days(data)
    val d = days.day(days.today)
    val goals = days.goals(days.today)
    val met = goals.count { it.met }
    val size = LocalSize.current
    val withRing = size.width.value >= 260
    val ringDp = 92f
    val listW = size.width.value - PAD.value * 2 - if (withRing) ringDp + 18 else 0f

    Frame(c, "today") {
        Row(GlanceModifier.fillMaxSize()) {
            if (withRing) {
                Column(GlanceModifier.width(ringDp.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        ImageProvider(ringBitmap(context, ringDp, 9f, (d.score ?: 0.0).toFloat(), c.accent, c.raised, pct(d.score), "day score", c.text, c.dim)),
                        "Day score ${pct(d.score)}", GlanceModifier.size(ringDp.dp),
                    )
                    Spacer(GlanceModifier.height(10.dp))
                    val streak = days.overallStreak().current
                    Text(if (streak > 0) "$streak day streak" else "No streak yet", style = ts(c.dim, 11.sp), maxLines = 1)
                }
                Spacer(GlanceModifier.width(18.dp))
            }
            Column(GlanceModifier.defaultWeight().fillMaxHeight()) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    BigText("Goals", 16f, c.text)
                    Spacer(GlanceModifier.defaultWeight())
                    Text(
                        if (!withRing) "$met/${goals.size} met · ${pct(d.score)}" else "$met of ${goals.size} met",
                        style = ts(if (met == goals.size && goals.isNotEmpty()) c.habits else c.dim, 11.sp, FontWeight.Medium),
                    )
                }
                Spacer(GlanceModifier.height(4.dp))
                LazyColumn(GlanceModifier.fillMaxSize()) {
                    items(goals, itemId = { it.key.hashCode().toLong() }) { g -> GoalRow(c, g, listW) }
                }
            }
        }
    }
}

@Composable
private fun GoalRow(c: WColors, g: GoalProgress, widthDp: Float) {
    val context = LocalContext.current
    val hue = goalHue(c, g)
    val custom = g.custom
    val click: Action = if (custom != null) actionRunCallback<StepGoalAction>(actionParametersOf(GoalKey to custom.id))
    else openApp(context, goalLink(g))
    val barColor = if (g.over) c.bad else hue
    Column(GlanceModifier.fillMaxWidth().padding(vertical = 5.dp).clickable(click)) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                (if (g.icon.isNotBlank()) g.icon + " " else "") + g.name,
                style = ts(c.text, 12.5.sp, FontWeight.Medium), maxLines = 1, modifier = GlanceModifier.defaultWeight(),
            )
            Text(
                if (g.met && g.dir == GoalDir.AT_LEAST) "✓ " + valueLabel(g) else valueLabel(g),
                style = ts(if (g.over) c.bad else if (g.met) hue else c.dim, 11.5.sp, FontWeight.Medium), maxLines = 1,
            )
            if (custom != null) {
                Spacer(GlanceModifier.width(6.dp))
                Box(GlanceModifier.size(20.dp).cornerRadius(10.dp).background(cp(c.tint(hue, 0.22f))), contentAlignment = Alignment.Center) {
                    Text("+", style = ts(hue, 13.sp, FontWeight.Bold))
                }
            }
        }
        Spacer(GlanceModifier.height(5.dp))
        Image(ImageProvider(barBitmap(context, widthDp, 5f, g.progress.toFloat(), barColor, c.raised)), null, GlanceModifier.fillMaxWidth().height(5.dp))
    }
}

private fun valueLabel(g: GoalProgress): String = if (g.longTerm) "${g.valueText()}/${g.targetText()}" + (g.daysLeft?.takeIf { it >= 0 && !g.met }?.let { " · ${it}d" } ?: "") else when (g.kind) {
    GoalKind.WATER -> "${g.valueText()}/${g.targetText()} L"
    GoalKind.SLEEP -> if (g.logged) g.valueText() else "—"
    GoalKind.WEIGHT -> if (g.logged) "${g.valueText()} → ${g.targetText()}" else "→ ${g.targetText()} kg"
    GoalKind.CALORIES -> "${g.valueText()}/${g.targetText()}"
    else -> "${g.valueText()}/${g.targetText()}${if (g.unit.isNotEmpty() && g.unit.length <= 5) " " + g.unit else ""}"
}

class SummaryWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = SummaryWidget() }

// =====================================================================
// 5. Weight — latest, change, trend and goal
// =====================================================================

class WeightWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent { WeightContent() }
}

@Composable
private fun WeightContent() {
    val context = LocalContext.current
    val data = rememberData(context)
    val c = colors(context, data)
    val days = Days(data)
    val size = LocalSize.current
    val series = days.series(Metric.Weight, 30)
    val trend = series.map { (d, _) -> days.weightAverage(d) }
    val latest = days.latestWeight()
    val loggedToday = days.weight(days.today) != null
    val goal = data.goals.weightKg
    val firstTrend = trend.firstOrNull { it != null }
    val lastTrend = trend.lastOrNull { it != null }
    val delta = if (firstTrend != null && lastTrend != null && trend.count { it != null } > 1) lastTrend - firstTrend else null
    // Green when moving toward the goal, red when moving away, neutral without a goal.
    val deltaColor = when {
        delta == null || abs(delta) < 0.05 -> c.dim
        goal == null || latest == null -> c.dim
        (goal - latest.kg) * delta > 0 -> c.habits
        else -> c.bad
    }
    val deltaText = delta?.let { (if (it < -0.05) "▼ " else if (it > 0.05) "▲ " else "") + "${num1(abs(it))} kg · 30d" }
    val toGoal = if (goal != null && latest != null) abs(latest.kg - goal) else null
    val wide = size.width.value >= 250

    Frame(c, "weight") {
        if (wide) {
            Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.width(118.dp).fillMaxHeight()) {
                    Text("Weight", style = ts(c.weight, 12.sp, FontWeight.Medium))
                    Spacer(GlanceModifier.height(2.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        BigText(latest?.let { num1(it.kg) } ?: "—", 30f, c.text)
                        Text(" kg", style = ts(c.dim, 12.sp), modifier = GlanceModifier.padding(bottom = 4.dp))
                    }
                    if (deltaText != null) Text(deltaText, style = ts(deltaColor, 11.sp, FontWeight.Medium), maxLines = 1)
                    Spacer(GlanceModifier.defaultWeight())
                    if (toGoal != null) Text(if (toGoal < 0.25) "Goal reached" else "${num1(toGoal)} kg to goal", style = ts(c.dim, 11.sp), maxLines = 1)
                    Spacer(GlanceModifier.height(4.dp))
                    WeighChip(c, loggedToday)
                }
                Spacer(GlanceModifier.width(12.dp))
                val cw = size.width.value - PAD.value * 2 - 130
                val ch = size.height.value - PAD.value * 2
                Image(ImageProvider(weightChartBitmap(context, series.map { it.second }, trend, goal, c, cw, ch)), "30-day trend", GlanceModifier.defaultWeight().fillMaxHeight())
            }
        } else {
            Column(GlanceModifier.fillMaxSize()) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Weight", style = ts(c.weight, 12.sp, FontWeight.Medium), modifier = GlanceModifier.defaultWeight())
                    WeighChip(c, loggedToday)
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    BigText(latest?.let { num1(it.kg) } ?: "—", if (size.width.value < 150) 26f else 30f, c.text)
                    Text(" kg", style = ts(c.dim, 12.sp), modifier = GlanceModifier.padding(bottom = 4.dp))
                }
                Text(
                    deltaText ?: (if (latest == null) "No weigh-ins yet" else "Trend builds after a few days"),
                    style = ts(if (deltaText != null) deltaColor else c.faint, 11.sp, FontWeight.Medium), maxLines = 1,
                )
                Spacer(GlanceModifier.height(6.dp))
                val footer = toGoal != null && size.height.value >= 170
                val cw = size.width.value - PAD.value * 2
                val ch = (size.height.value - PAD.value * 2 - 70 - if (footer) 18 else 0).coerceAtLeast(24f)
                Image(ImageProvider(weightChartBitmap(context, series.map { it.second }, trend, goal, c, cw, ch)), "30-day trend", GlanceModifier.fillMaxWidth().defaultWeight())
                if (footer) {
                    Spacer(GlanceModifier.height(4.dp))
                    Text(
                        if (toGoal!! < 0.25) "Goal ${num1(goal!!)} kg · reached" else "Goal ${num1(goal!!)} kg · ${num1(toGoal)} to go",
                        style = ts(c.faint, 10.5.sp), maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun WeighChip(c: WColors, loggedToday: Boolean) {
    Box(
        GlanceModifier.height(22.dp).background(cp(if (loggedToday) c.tint(c.weight, 0.2f) else c.raised)).cornerRadius(11.dp).padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (loggedToday) "✓ today" else "Weigh in", style = ts(if (loggedToday) c.weight else c.text, 10.5.sp, FontWeight.Medium))
    }
}

class WeightWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = WeightWidget() }
