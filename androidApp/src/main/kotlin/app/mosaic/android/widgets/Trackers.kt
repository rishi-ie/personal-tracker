package app.mosaic.android.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalGlanceId
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import app.mosaic.android.MosaicApp
import app.mosaic.core.ActivityEntry
import app.mosaic.core.AppData
import app.mosaic.core.Days
import app.mosaic.core.FoodEntry
import app.mosaic.core.GoalDir
import app.mosaic.core.GoalPeriod
import app.mosaic.core.HabitKind
import app.mosaic.core.Meal
import app.mosaic.core.minusDays
import app.mosaic.core.Now
import app.mosaic.core.ScheduleKind
import app.mosaic.core.addWaterContainer
import app.mosaic.core.formatDuration
import app.mosaic.core.formatMinute
import app.mosaic.core.habitValue
import app.mosaic.core.key
import app.mosaic.core.litresText
import app.mosaic.core.newId
import app.mosaic.core.num1
import app.mosaic.core.setHabitValue
import app.mosaic.core.stepGoal
import app.mosaic.core.tapHabit
import app.mosaic.core.upsertActivity
import app.mosaic.core.upsertFood
import kotlin.math.roundToInt

// One layout for every "track one thing" widget: water, food, sleep, activity,
// and any habit or goal. Each target only describes what to show and which
// one-tap buttons it offers; the layout adapts the same way at every size.

internal class WButton(val main: String, val sub: String?, val action: Action, val description: String)

internal class TrackerSpec(
    val label: String,
    val hue: Color,
    val hero: String,
    val heroUnit: String,
    val status: String,
    val statusColor: Color,
    val progress: Float,
    val topRight: String?,
    val buttons: List<WButton>,
    val link: String,
    val marker: Float? = null,
    val ringText: String? = null,
)

private val KindKey = ActionParameters.Key<String>("qk")
private val IdKey = ActionParameters.Key<String>("qid")
private val AmountKey = ActionParameters.Key<Double>("qn")

private fun quick(kind: String, id: String, amount: Double = 1.0): Action =
    actionRunCallback<QuickAction>(actionParametersOf(KindKey to kind, IdKey to id, AmountKey to amount))

private fun pct(v: Float) = "${(v * 100).roundToInt()}%"

private fun mealFor(minute: Int): Meal = when (minute / 60) {
    in 4..10 -> Meal.BREAKFAST
    in 11..15 -> Meal.LUNCH
    in 18..22 -> Meal.DINNER
    else -> Meal.SNACK
}

/** Every one-tap log from a tracker widget comes through here. */
class QuickAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val kind = parameters[KindKey] ?: return
        val id = parameters[IdKey] ?: return
        val n = parameters[AmountKey] ?: 1.0
        val store = MosaicApp.store(context)
        val today = Now.today()
        val minute = Now.minute()
        store.update { d ->
            when (kind) {
                "water" -> d.addWaterContainer(today, id)
                "food" -> d.savedFoods.firstOrNull { it.name == id }?.let { f ->
                    d.upsertFood(FoodEntry(newId(), today.key, minute, mealFor(minute), f.name, f.kcal, f.proteinG))
                } ?: d
                "activity" -> d.upsertActivity(ActivityEntry(newId(), today.key, minute, id, n.toInt()))
                "habit" -> if (n <= 1.0) d.tapHabit(id, today) else d.setHabitValue(id, today, d.habitValue(id, today) + n)
                "goal" -> d.stepGoal(id, today, n.toInt())
                else -> d
            }
        }
        store.flush()
        Widgets.updateAll(context)
    }
}

internal fun buildSpec(context: Context, data: AppData, days: Days, c: WColors, target: String): TrackerSpec? {
    val today = days.today
    val d = days.day(today)
    val g = data.goals
    fun open(link: String): Action = openApp(context, link)
    return when {
        target == "water" -> {
            val ml = d.waterMl
            val goal = g.waterMl.coerceAtLeast(1)
            val p = ml.toFloat() / goal
            val r = data.reminders
            val pace = ((Now.minute() - r.waterStart).toFloat() / (r.waterEnd - r.waterStart).coerceAtLeast(1)).coerceIn(0f, 1f)
            val behind = p + 0.05f < pace
            val last = days.waterEntries(today).lastOrNull()
            TrackerSpec(
                "Water", c.water, litresText(ml.toDouble()), "/ ${litresText(goal.toDouble())} L",
                when { ml >= goal -> "Goal reached"; behind -> "${litresText((goal - ml).toDouble())} L to go · behind pace"; else -> "${litresText((goal - ml).toDouble())} L to go · on pace" },
                when { ml >= goal -> c.water; behind -> c.food; else -> c.dim },
                p, last?.let { "last ${formatMinute(it.minute)}" } ?: pct(p),
                data.prefs.quickContainers.mapNotNull { q -> data.containers.firstOrNull { it.id == q } }.take(2).map {
                    WButton(if (it.ml >= 1000) "+${num1(it.ml / 1000.0)}" else "+${it.ml}", if (it.ml >= 1000) "L" else "ml", quick("water", it.id), "Add ${it.ml} ml")
                },
                "water", marker = pace.takeIf { ml < goal }, ringText = pct(p),
            )
        }
        target == "food" -> {
            val p = d.kcal.toFloat() / g.kcal.coerceAtLeast(1)
            val over = d.kcal > g.kcal
            val saved = data.savedFoods.sortedWith(compareByDescending<app.mosaic.core.SavedFood> { it.uses }.thenByDescending { it.lastUsed }).take(2)
            TrackerSpec(
                "Food", c.food, "${d.kcal}", "/ ${g.kcal} kcal",
                "${num1(d.proteinG)} / ${num1(g.proteinG)} g protein" + if (over) " · ${d.kcal - g.kcal} over" else "",
                if (over) c.bad else if (d.proteinG >= g.proteinG) c.habits else c.dim,
                p, "${days.foodEntries(today).size} logged",
                saved.map { f -> WButton("+" + f.name.take(7), "${f.kcal}", quick("food", f.name), "Log ${f.name}") } +
                    WButton("+", "meal", open("log:food"), "Log a meal"),
                "food", ringText = pct(p),
            )
        }
        target == "sleep" -> {
            val sl = d.sleep
            val p = (sl?.durationMin ?: 0).toFloat() / g.sleepMin.coerceAtLeast(1)
            val week = (0 until 7).mapNotNull { days.sleep(today.minusDays(it))?.durationMin }
            TrackerSpec(
                "Sleep", c.sleep, sl?.let { formatDuration(it.durationMin) } ?: "—", "/ ${formatDuration(g.sleepMin)}",
                sl?.let { "${formatMinute(it.bedMinute)} → ${formatMinute(it.wakeMinute)} · " + "●".repeat(it.quality) + "○".repeat(5 - it.quality) } ?: "Last night isn't logged yet",
                if (sl == null) c.faint else c.dim,
                p, if (week.isNotEmpty()) "avg ${formatDuration(week.average().toInt())}" else null,
                listOf(WButton("+", if (sl == null) "log" else "edit", open("log:sleep"), "Log sleep")),
                "sleep", ringText = if (sl == null) "—" else pct(p),
            )
        }
        target == "activity" -> {
            val goal = g.activityMin
            val p = if (goal > 0) d.activityMin.toFloat() / goal else if (d.activityMin > 0) 1f else 0f
            val lastType = data.activities.maxByOrNull { it.date + formatMinute(it.minute) }?.typeId
                ?: data.activityTypes.firstOrNull { !it.archived }?.id
            val typeName = data.activityTypes.firstOrNull { it.id == lastType }?.name ?: "Activity"
            TrackerSpec(
                "Activity", c.activity, "${d.activityMin}", if (goal > 0) "/ $goal min" else "min",
                days.activityEntries(today).lastOrNull()?.let { e -> "Last: ${data.activityTypes.firstOrNull { it.id == e.typeId }?.name ?: "activity"} · ${e.minutes} min" }
                    ?: "Nothing logged yet today",
                c.dim, p, "${days.activityEntries(today).size} sessions",
                (if (lastType != null) listOf(
                    WButton("+15", "min", quick("activity", lastType, 15.0), "Add 15 minutes of $typeName"),
                    WButton("+30", "min", quick("activity", lastType, 30.0), "Add 30 minutes of $typeName"),
                ) else emptyList()) + WButton("+", "other", open("log:activity"), "Log an activity"),
                "activity", ringText = if (goal > 0) pct(p) else "${d.activityMin}m",
            )
        }
        target.startsWith("habit:") -> {
            val id = target.removePrefix("habit:")
            val h = data.habits.firstOrNull { it.id == id && !it.archived } ?: return null
            val v = data.habitValue(id, today)
            val comp = days.completion(h, v).toFloat()
            val streak = days.habitStreak(id).current
            val weekly = h.schedule.kind == ScheduleKind.TIMES_PER_WEEK
            val running = data.timers.containsKey(id)
            val name = (h.icon + " " + h.name).trim()
            when (h.kind) {
                HabitKind.BOOL -> TrackerSpec(
                    name, c.habits, if (v >= 1) "Done" else "Not yet", "",
                    if (weekly) "${days.weekDone(h, today)}/${h.schedule.timesPerWeek} this week" else if (v >= 1) "Nice work" else "Tap ✓ when it's done",
                    if (v >= 1) c.habits else c.dim, comp, if (streak > 0) "$streak ${if (weekly) "wk" else "day"} streak" else null,
                    listOf(WButton(if (v >= 1) "↺" else "✓", if (v >= 1) "undo" else "done", quick("habit", id), if (v >= 1) "Mark not done" else "Mark done")),
                    "habit:$id", ringText = if (v >= 1) "✓" else "",
                )
                HabitKind.COUNT -> TrackerSpec(
                    name, c.habits, num1(v), "/ ${num1(h.target)} ${h.unit}".trimEnd(),
                    if (comp >= 1f) "Target hit" else "${num1(h.target - v)} ${h.unit} to go".trim(),
                    if (comp >= 1f) c.habits else c.dim, comp, if (streak > 0) "$streak day streak" else null,
                    listOf(
                        WButton("+1", h.unit.take(5).ifBlank { null }, quick("habit", id), "Add 1"),
                        WButton("+5", h.unit.take(5).ifBlank { null }, quick("habit", id, 5.0), "Add 5"),
                        WButton("+", "exact", open("log:habit:$id"), "Enter a number"),
                    ),
                    "habit:$id", ringText = pct(comp),
                )
                HabitKind.TIMED -> TrackerSpec(
                    name, c.habits, num1(v), "/ ${num1(h.target)} min",
                    if (running) "Timer running · tap ■ to stop" else if (comp >= 1f) "Target hit" else "Tap ▶ to start the timer",
                    if (running) c.habits else c.dim, comp, if (streak > 0) "$streak day streak" else null,
                    listOf(WButton(if (running) "■" else "▶", if (running) "stop" else "start", quick("habit", id), if (running) "Stop timer" else "Start timer")),
                    "habit:$id", ringText = pct(comp),
                )
            }
        }
        target.startsWith("goal:") -> {
            val id = target.removePrefix("goal:")
            val gp = days.goals(today).firstOrNull { it.custom?.id == id } ?: return null
            val goal = gp.custom!!
            val name = (goal.icon + " " + goal.name).trim()
            val unit = goal.unit.take(6).ifBlank { null }
            val step = goal.step
            TrackerSpec(
                name, if (gp.over) c.bad else c.accent, gp.valueText(),
                "/ ${gp.targetText()} ${goal.unit}".trimEnd() + if (goal.period == GoalPeriod.LONG_TERM) " total" else "",
                gp.status(), if (gp.over) c.bad else if (gp.met) c.habits else c.dim,
                gp.progress.toFloat(),
                if (goal.period == GoalPeriod.LONG_TERM) "today +${num1(gp.todayValue)}" else if (goal.dir == GoalDir.AT_MOST) "limit" else null,
                listOf(
                    WButton("+${num1(step)}", unit, quick("goal", id), "Add ${num1(step)}"),
                    WButton("+${num1(step * 5)}", unit, quick("goal", id, 5.0), "Add ${num1(step * 5)}"),
                    WButton("+", "exact", open("log:goal:$id"), "Enter a number"),
                ),
                "log:goal:$id", ringText = pct(gp.progress.toFloat()),
            )
        }
        else -> null
    }
}

// ---------------- layout ----------------

@Composable
internal fun TrackerContent(spec: TrackerSpec?, c: WColors, emptyText: String = "Tap to choose what to track", emptyAction: Action? = null) {
    val context = LocalContext.current
    val size = LocalSize.current
    val short = size.height.value < 130
    val wide = size.width.value >= 230
    Frame(c, if (spec == null) null else spec.link, pad = if (short) 12.dp else PAD) {
        if (spec == null) {
            Box(GlanceModifier.fillMaxSize().let { m -> emptyAction?.let { m.clickable(it) } ?: m }, contentAlignment = Alignment.Center) {
                Text(emptyText, style = ts(c.dim, 12.sp))
            }
            return@Frame
        }
        when {
            // Short and wide: big round buttons on the right, full height.
            short && wide -> Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                val showRing = size.width.value >= 300 && spec.ringText != null
                if (showRing) {
                    val ring = (size.height.value - 26).coerceIn(48f, 84f)
                    Image(
                        ImageProvider(ringBitmap(context, ring, ring * 0.1f, spec.progress, spec.hue, c.raised, spec.ringText, null, c.text, c.dim)),
                        "${spec.label} ${pct(spec.progress)}", GlanceModifier.size(ring.dp),
                    )
                    Spacer(GlanceModifier.width(12.dp))
                }
                Column(GlanceModifier.defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (showRing) spec.label else "${spec.label} · ${pct(spec.progress)}", style = ts(spec.hue, 12.sp, FontWeight.Medium), maxLines = 1)
                    Hero(spec, c, 24f)
                    Text(spec.status, style = ts(spec.statusColor, 11.sp), maxLines = 1)
                }
                val d = (size.height.value - 24).coerceIn(44f, 60f)
                val n = if (size.width.value >= 300) 3 else 2
                spec.buttons.take(n).forEach { b ->
                    Spacer(GlanceModifier.width(8.dp))
                    RoundButton(c, spec.hue, b, d.dp)
                }
            }
            // Short and narrow: just the number and one round button.
            short -> Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight()) {
                    Text(spec.label, style = ts(spec.hue, 12.sp, FontWeight.Medium), maxLines = 1)
                    Hero(spec, c, 22f)
                }
                spec.buttons.firstOrNull()?.let { RoundButton(c, spec.hue, it, (size.height.value - 24).coerceIn(40f, 56f).dp) }
            }
            else -> Column(GlanceModifier.fillMaxSize()) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(spec.label, style = ts(spec.hue, 12.sp, FontWeight.Medium), maxLines = 1, modifier = GlanceModifier.defaultWeight())
                    spec.topRight?.let { Text(it, style = ts(c.faint, 11.sp), maxLines = 1) }
                }
                Spacer(GlanceModifier.height(4.dp))
                Hero(spec, c, if (size.width.value < 150) 28f else 34f)
                Text(spec.status, style = ts(spec.statusColor, 11.sp), maxLines = 2)
                Spacer(GlanceModifier.defaultWeight())
                Image(
                    ImageProvider(barBitmap(context, size.width.value - PAD.value * 2, 8f, spec.progress, spec.hue, c.raised, spec.marker, c.text.copy(alpha = 0.55f))),
                    "Progress ${pct(spec.progress)}", GlanceModifier.fillMaxWidth().height(8.dp),
                )
                if (size.height.value >= 140 && spec.buttons.isNotEmpty()) {
                    Spacer(GlanceModifier.height(10.dp))
                    val n = when { size.width.value >= 250 -> 3; size.width.value >= 160 -> 2; else -> 1 }
                    Row(GlanceModifier.fillMaxWidth()) {
                        spec.buttons.take(n).forEachIndexed { i, b ->
                            if (i > 0) Spacer(GlanceModifier.width(8.dp))
                            PillButton(c, spec.hue, b, GlanceModifier.defaultWeight())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Hero(spec: TrackerSpec, c: WColors, sizeSp: Float) {
    Row(verticalAlignment = Alignment.Bottom) {
        BigText(spec.hero, sizeSp, c.text)
        if (spec.heroUnit.isNotEmpty()) Text(" ${spec.heroUnit}", style = ts(c.dim, 12.sp), maxLines = 1, modifier = GlanceModifier.padding(bottom = (sizeSp * 0.12f).dp))
    }
}

/** A circle: the amount on top, the unit underneath. */
@Composable
private fun RoundButton(c: WColors, hue: Color, b: WButton, d: Dp) {
    Column(
        GlanceModifier.size(d).cornerRadius(d / 2).background(cp(c.tint(hue, if (c.dark) 0.2f else 0.13f))).clickable(b.action),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val small = b.main.length > 4
        if (b.main == "+") Text("+", style = ts(hue, 20.sp, FontWeight.Bold))
        else BigText(b.main, if (small) 11f else 14f, c.text, description = b.description)
        if (b.sub != null && d.value >= 48) Text(b.sub, style = ts(c.dim, 9.sp), maxLines = 1)
    }
}

/** A capsule, fully rounded at both ends. */
@Composable
private fun PillButton(c: WColors, hue: Color, b: WButton, modifier: GlanceModifier) {
    Box(
        modifier.height(40.dp).cornerRadius(20.dp).background(cp(c.tint(hue, if (c.dark) 0.2f else 0.13f))).clickable(b.action),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (b.main == "+") Text("+", style = ts(hue, 16.sp, FontWeight.Bold))
            else {
                Text(b.main.take(1), style = ts(hue, 14.sp, FontWeight.Bold))
                Text(b.main.drop(1), style = ts(c.text, 13.sp, FontWeight.Medium), maxLines = 1)
            }
            if (b.sub != null) Text(" ${b.sub}", style = ts(c.dim, 11.sp), maxLines = 1)
        }
    }
}

// ---------------- widgets ----------------

/** Water, Food, Sleep and Activity: fixed targets, nothing to configure. */
abstract class FixedTrackerWidget(private val target: String) : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent {
        val data = rememberData(context)
        val c = colors(context, data)
        TrackerContent(buildSpec(context, data, Days(data), c, target), c)
    }
}

class WaterWidget : FixedTrackerWidget("water")
class FoodWidget : FixedTrackerWidget("food")
class SleepWidget : FixedTrackerWidget("sleep")
class ActivityWidget : FixedTrackerWidget("activity")

class WaterWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = WaterWidget() }
class FoodWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = FoodWidget() }
class SleepWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = SleepWidget() }
class ActivityWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = ActivityWidget() }

internal val TrackerTargetKey = stringPreferencesKey("target")

/** Any single habit or goal, chosen when the widget is placed (and changeable later). */
class TrackerWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        provideContent {
            val data = rememberData(context)
            val c = colors(context, data)
            val target = currentState<Preferences>()[TrackerTargetKey]
            val choose = actionStartActivity(
                Intent(context, TrackerConfigActivity::class.java)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            val spec = target?.let { buildSpec(context, data, Days(data), c, it) }
            TrackerContent(
                spec, c,
                emptyText = if (target == null) "Tap to choose a habit or goal" else "That one was deleted. Tap to pick another.",
                emptyAction = choose,
            )
        }
    }
}

class TrackerWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = TrackerWidget() }

internal suspend fun refreshTrackers(context: Context) {
    runCatching { WaterWidget().updateAll(context) }
    runCatching { FoodWidget().updateAll(context) }
    runCatching { SleepWidget().updateAll(context) }
    runCatching { ActivityWidget().updateAll(context) }
    runCatching { TrackerWidget().updateAll(context) }
}

