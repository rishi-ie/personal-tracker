package app.mosaic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.mosaic.core.HabitKind
import app.mosaic.core.Metric
import app.mosaic.core.ScheduleKind
import app.mosaic.core.formatDuration
import app.mosaic.core.formatMinute
import app.mosaic.core.minusDays
import app.mosaic.core.key
import app.mosaic.core.upsertHabit
import app.mosaic.ui.LocalApp
import app.mosaic.ui.LocalData
import app.mosaic.ui.LocalDays
import app.mosaic.ui.Page
import app.mosaic.ui.Route
import app.mosaic.ui.Sheet
import app.mosaic.ui.components.BarChart
import app.mosaic.ui.components.Caption
import app.mosaic.ui.components.Dots
import app.mosaic.ui.components.GhostButton
import app.mosaic.ui.components.Group
import app.mosaic.ui.components.HeatLegend
import app.mosaic.ui.components.Heatmap
import app.mosaic.ui.components.Ic
import app.mosaic.ui.components.IconButton
import app.mosaic.ui.components.MCard
import app.mosaic.ui.components.PrimaryButton
import app.mosaic.ui.components.SectionHeader
import app.mosaic.ui.components.Segmented
import app.mosaic.ui.components.TrendChart
import app.mosaic.ui.components.fmt1
import app.mosaic.ui.components.fmtInt
import app.mosaic.ui.components.fmtLitres
import app.mosaic.ui.components.pressable
import app.mosaic.ui.theme.M
import kotlinx.datetime.LocalDate

@Composable
fun DetailScreen(metric: Metric) {
    val app = LocalApp.current
    val data = LocalData.current
    val days = LocalDays.current
    val today = days.today
    val color = M.c.of(metric)
    var range by remember { mutableIntStateOf(30) }
    val series = remember(days, metric, range) { days.series(metric, range) }
    val logged = series.mapNotNull { it.second }
    val g = data.goals

    val (headline, unit, goalText, goal) = when (metric) {
        Metric.Water -> Quad(fmtLitres(days.waterMl(today).toDouble()), "L today", "Goal ${fmtLitres(g.waterMl.toDouble())} L", g.waterMl.toDouble())
        Metric.Food -> Quad(fmtInt(days.day(today).kcal.toDouble()), "kcal today", "Target ${fmtInt(g.kcal.toDouble())} kcal · ${fmt1(g.proteinG)} g protein", g.kcal.toDouble())
        Metric.Sleep -> Quad(days.sleep(today)?.let { formatDuration(it.durationMin) } ?: "—", "last night", "Goal ${formatDuration(g.sleepMin)}", g.sleepMin.toDouble())
        Metric.Weight -> Quad(days.latestWeight()?.let { fmt1(it.kg) } ?: "—", "kg", g.weightKg?.let { "Goal ${fmt1(it)} kg" } ?: "No goal set", g.weightKg)
        Metric.Activity -> Quad("${days.day(today).activityMin}", "min today", if (g.activityMin > 0) "Goal ${g.activityMin} min" else "No daily goal", g.activityMin.toDouble().takeIf { it > 0 })
        else -> Quad("", "", "", null)
    }
    val add: Sheet = when (metric) {
        Metric.Water -> Sheet.Water(today)
        Metric.Food -> Sheet.Food(today)
        Metric.Sleep -> Sheet.Sleep(today)
        Metric.Weight -> Sheet.Weight(today)
        else -> Sheet.Activity(today)
    }

    Page(metricName(metric, days), actions = { IconButton(Ic.Plus, tint = M.c.onAccent, bg = color) { app.open(add) } }) {
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(start = 4.dp)) {
            Text(headline, style = M.t.display, color = M.c.text)
            Text(" $unit", style = M.t.label, color = M.c.dim, modifier = Modifier.padding(bottom = 10.dp))
        }
        Caption(goalText, modifier = Modifier.padding(start = 4.dp))
        Spacer(Modifier.height(16.dp))
        Segmented(listOf(7 to "Week", 30 to "Month", 365 to "Year"), range) { range = it }
        Spacer(Modifier.height(12.dp))
        MCard(Modifier.fillMaxWidth()) {
            if (metric == Metric.Weight) {
                val trend = remember(days, range) { series.map { (d, _) -> days.weightAverage(d) } }
                if (logged.isEmpty()) Caption("No weigh-ins yet.")
                else TrendChart(series.map { it.second }, trend, color, goal = goal, unit = "", key = range)
            } else {
                BarChart(series.map { it.second }, color, goal = goal, key = range)
            }
            Spacer(Modifier.height(10.dp))
            Row {
                Caption(rangeLabel(range), modifier = Modifier.weight(1f), color = M.c.faint)
                if (logged.isNotEmpty()) Caption("Avg ${avgLabel(metric, logged.average())}")
            }
        }
        if (metric == Metric.Food) {
            val p = remember(days, range) { series.map { (d, _) -> days.day(d).proteinG.takeIf { it > 0 } } }
            Spacer(Modifier.height(10.dp))
            MCard(Modifier.fillMaxWidth()) {
                Caption("Protein (g)")
                Spacer(Modifier.height(8.dp))
                BarChart(p, color, goal = g.proteinG, height = 110.dp, key = "p$range")
            }
        }

        SectionHeader("Every day")
        MCard(Modifier.fillMaxWidth()) {
            Heatmap(
                from = days.firstDay, to = today,
                value = { days.value(metric, it) }, hue = color, cell = 14.dp,
                weekStartsMonday = data.prefs.weekStartsMonday, animateKey = metric,
                onCell = { app.push(Route.Day(it)) },
            )
            Spacer(Modifier.height(10.dp))
            HeatLegend(color, Modifier.align(Alignment.End))
        }
        val streak = remember(days, metric) { days.metricStreak(metric) }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(if (metric == Metric.Weight) "Weigh-in streak" else "Goal streak", "${streak.current}", "days", Modifier.weight(1f), color)
            StatCard("Longest", "${streak.longest}", "days", Modifier.weight(1f))
            val hit = series.count { (d, _) -> (days.value(metric, d) ?: 0.0) >= 1.0 }
            StatCard("Goal hit", "${if (range > 0) hit * 100 / range else 0}%", "of ${range}d", Modifier.weight(1f))
        }

        SectionHeader("Log")
        LogList(metric)
    }
}

private data class Quad(val a: String, val b: String, val c: String, val d: Double?)

private fun rangeLabel(r: Int) = when (r) { 7 -> "Last 7 days"; 30 -> "Last 30 days"; else -> "Last 12 months" }

private fun avgLabel(m: Metric, v: Double) = when (m) {
    Metric.Water -> "${fmtLitres(v)} L"
    Metric.Food -> "${fmtInt(v)} kcal"
    Metric.Sleep -> formatDuration(v.toInt())
    Metric.Weight -> "${fmt1(v)} kg"
    Metric.Activity -> "${v.toInt()} min"
    else -> fmt1(v)
}

/** Every entry of the last 60 days, newest first. Tap to edit. */
@Composable
private fun LogList(metric: Metric) {
    val app = LocalApp.current
    val data = LocalData.current
    val days = LocalDays.current
    val today = days.today
    val dates = (0 until 60).map { today.minusDays(it) }
    var shown = 0
    Group {
        dates.forEach { d ->
            val rows: List<Triple<String, String, () -> Unit>> = when (metric) {
                Metric.Water -> days.waterEntries(d).reversed().map { e ->
                    val name = data.drinkTypes.firstOrNull { it.id == e.drinkId }?.name ?: "Drink"
                    Triple("$name · ${e.ml} ml", formatMinute(e.minute)) { app.open(Sheet.Water(d, e.id)) }
                }
                Metric.Food -> days.foodEntries(d).reversed().map { e ->
                    Triple(e.name, "${e.kcal} kcal · ${fmt1(e.proteinG)} g · ${formatMinute(e.minute)}") { app.open(Sheet.Food(d, e.id)) }
                }
                Metric.Sleep -> listOfNotNull(days.sleep(d)).map { e ->
                    Triple(formatDuration(e.durationMin), "${formatMinute(e.bedMinute)} → ${formatMinute(e.wakeMinute)} · quality ${e.quality}/5") { app.open(Sheet.Sleep(d)) }
                }
                Metric.Weight -> listOfNotNull(days.weight(d)).map { kg ->
                    Triple("${fmt1(kg)} kg", days.weightAverage(d)?.let { "7-day avg ${fmt1(it)}" } ?: "") { app.open(Sheet.Weight(d)) }
                }
                Metric.Activity -> days.activityEntries(d).reversed().map { e ->
                    val name = data.activityTypes.firstOrNull { it.id == e.typeId }?.name ?: "Activity"
                    Triple("$name · ${e.minutes} min", listOf(formatMinute(e.minute), e.note).filter { it.isNotBlank() }.joinToString(" · ")) { app.open(Sheet.Activity(d, e.id)) }
                }
                else -> emptyList()
            }
            if (rows.isNotEmpty()) {
                Text(
                    if (d == today) "Today" else longDate(d), style = M.t.caption, color = M.c.faint,
                    modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 2.dp),
                )
                rows.forEach { (title, sub, onClick) ->
                    shown++
                    Row(Modifier.fillMaxWidth().pressable(onClick, scale = 0.99f).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(title, style = M.t.body, color = M.c.text, modifier = Modifier.weight(1f))
                        Caption(sub)
                    }
                }
            }
        }
        if (shown == 0) Caption("Nothing logged in the last 60 days.", modifier = Modifier.padding(16.dp))
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
fun HabitDetailScreen(id: String) {
    val app = LocalApp.current
    val data = LocalData.current
    val days = LocalDays.current
    val habit = data.habits.firstOrNull { it.id == id }
    if (habit == null) { Page("Habit") { Caption("This habit was deleted.") }; return }
    val today = days.today
    val weekly = habit.schedule.kind == ScheduleKind.TIMES_PER_WEEK
    val streak = remember(days, id) { days.habitStreak(id) }
    val title = (habit.icon + " " + habit.name).trim()
    val sched = when (habit.schedule.kind) {
        ScheduleKind.DAILY -> "Every day"
        ScheduleKind.WEEKDAYS -> habit.schedule.weekdays.sorted().joinToString(" ") { listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")[it - 1] }
        ScheduleKind.TIMES_PER_WEEK -> "${habit.schedule.timesPerWeek}× a week"
    }
    val target = when (habit.kind) {
        HabitKind.BOOL -> "Yes / no"
        HabitKind.COUNT -> "${fmt1(habit.target)} ${habit.unit}".trim()
        HabitKind.TIMED -> "${fmt1(habit.target)} min"
    }
    Page(title, "$sched · $target", actions = { IconButton(Ic.Edit) { app.push(Route.EditHabit(id)) } }) {
        MCard(Modifier.fillMaxWidth()) {
            Heatmap(
                from = days.firstDay, to = today,
                value = { days.value(Metric.OneHabit(id), it) }, hue = M.c.habits, cell = 14.dp,
                weekStartsMonday = data.prefs.weekStartsMonday, animateKey = id,
                onCell = { app.push(Route.Day(it)) },
            )
            Spacer(Modifier.height(10.dp))
            HeatLegend(M.c.habits, Modifier.align(Alignment.End))
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val u = if (weekly) "weeks" else "days"
            StatCard("Current", "${streak.current}", u, Modifier.weight(1f), M.c.habits)
            StatCard("Longest", "${streak.longest}", u, Modifier.weight(1f))
            StatCard("Done", "${streak.goodDays}", "times", Modifier.weight(1f))
        }
        if (habit.kind != HabitKind.BOOL) {
            SectionHeader("Last 30 days")
            MCard(Modifier.fillMaxWidth()) {
                BarChart((29 downTo 0).map { val d = today.minusDays(it); data.habitLogs[d.key]?.get(id) }, M.c.habits, goal = habit.target, height = 120.dp)
            }
        }
        Spacer(Modifier.height(20.dp))
        GhostButton(if (habit.archived) "Restore habit" else "Archive habit") {
            app.undoable(if (habit.archived) "Habit restored" else "Habit archived") { it.upsertHabit(habit.copy(archived = !habit.archived)) }
        }
    }
}

