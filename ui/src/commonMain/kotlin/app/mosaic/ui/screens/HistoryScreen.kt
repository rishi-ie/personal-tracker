package app.mosaic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.mosaic.core.Days
import app.mosaic.core.Metric
import app.mosaic.core.minusDays
import app.mosaic.ui.LocalApp
import app.mosaic.ui.LocalData
import app.mosaic.ui.LocalDays
import app.mosaic.ui.Route
import app.mosaic.ui.components.Caption
import app.mosaic.ui.components.HeatLegend
import app.mosaic.ui.components.Heatmap
import app.mosaic.ui.components.MCard
import app.mosaic.ui.components.Pill
import app.mosaic.ui.components.rememberHaptics
import app.mosaic.ui.components.pressable
import app.mosaic.ui.theme.M
import kotlinx.datetime.LocalDate

fun metricName(m: Metric, days: Days): String = when (m) {
    Metric.Overall -> "Overall"
    Metric.Habits -> "Habits"
    Metric.Water -> "Water"
    Metric.Food -> "Food"
    Metric.Sleep -> "Sleep"
    Metric.Weight -> "Weight"
    Metric.Activity -> "Activity"
    is Metric.OneHabit -> days.data.habits.firstOrNull { it.id == m.id }?.let { (it.icon + " " + it.name).trim() } ?: "Habit"
    is Metric.Goal -> days.data.customGoals.firstOrNull { it.id == m.id }?.let { (it.icon + " " + it.name).trim() } ?: "Goal"
}

@Composable
fun HistoryScreen() {
    val app = LocalApp.current
    val days = LocalDays.current
    val data = LocalData.current
    val h = rememberHaptics()
    var selectedMetric by remember { mutableStateOf<Metric>(Metric.Overall) }
    val metric = selectedMetric
    val metrics = listOf(Metric.Overall, Metric.Habits, Metric.Water, Metric.Food, Metric.Sleep, Metric.Weight, Metric.Activity) +
        data.habits.filter { !it.archived }.map { Metric.OneHabit(it.id) } +
        data.customGoals.filter { !it.archived }.map { Metric.Goal(it.id) }
    val hue = M.c.of(metric)
    // The graph starts at first use but always shows at least ~5 months so it reads as a grid.
    val from = days.firstDay

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(start = 20.dp, end = 20.dp, top = 14.dp)) {
            Caption("HISTORY")
            Text("Your mosaic", style = M.t.title, color = M.c.text)
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            metrics.forEach { m ->
                Pill(metricName(m, days), selected = m == metric, color = M.c.of(m)) { h.tick(); selectedMetric = m }
            }
        }
        MCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), padding = 16.dp) {
            Heatmap(
                from = from,
                to = days.today,
                value = { days.value(metric, it) },
                hue = hue,
                cell = 15.dp,
                gap = 3.5.dp,
                weekStartsMonday = data.prefs.weekStartsMonday,
                animateKey = metric,
                onCell = { d -> h.tick(); app.push(Route.Day(d)) },
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Caption("Tap a day to see or edit it", modifier = Modifier.weight(1f), color = M.c.faint)
                HeatLegend(hue)
            }
        }
        val streak = remember(days, metric) { days.metricStreak(metric) }
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("Current streak", "${streak.current}", if (metric is Metric.OneHabit && isWeekly(days, metric)) "weeks" else "days", Modifier.weight(1f), hue)
            StatCard("Longest", "${streak.longest}", if (metric is Metric.OneHabit && isWeekly(days, metric)) "weeks" else "days", Modifier.weight(1f))
            StatCard(if (metric == Metric.Overall) "Good days" else "Days done", "${streak.goodDays}", "total", Modifier.weight(1f))
        }
        if (metric != Metric.Overall) {
            Text(
                "Open ${metricName(metric, days)} details →",
                style = M.t.label, color = M.c.dim,
                modifier = Modifier.padding(horizontal = 16.dp).pressable({
                    val m = metric
                    when (m) {
                        is Metric.OneHabit -> app.push(Route.HabitDetail(m.id))
                        is Metric.Goal -> app.push(Route.EditGoal(m.id))
                        else -> app.push(Route.Detail(m))
                    }
                }).padding(horizontal = 4.dp, vertical = 8.dp),
            )
        }
        if (metric == Metric.Overall) BreakdownCard(days.today)
        Spacer(Modifier.height(130.dp))
    }
}

private fun isWeekly(days: Days, m: Metric.OneHabit) =
    days.data.habits.firstOrNull { it.id == m.id }?.schedule?.kind == app.mosaic.core.ScheduleKind.TIMES_PER_WEEK

@Composable
fun StatCard(label: String, value: String, unit: String, modifier: Modifier = Modifier, color: Color = M.c.text) {
    MCard(modifier, padding = 14.dp) {
        Caption(label)
        Text(value, style = M.t.number, color = color)
        Caption(unit, color = M.c.faint)
    }
}

@Composable
private fun BreakdownCard(date: LocalDate) {
    val days = LocalDays.current
    val d = days.day(date)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text("Today's score is made of", style = M.t.label, color = M.c.dim, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp, top = 6.dp))
        MCard(Modifier.fillMaxWidth()) {
            d.parts.forEach { (c, v) ->
                Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(c.name.lowercase().replaceFirstChar { it.uppercase() }, style = M.t.body, color = M.c.text, modifier = Modifier.width(110.dp))
                    app.mosaic.ui.components.Bar(v.toFloat(), M.c.accent, Modifier.weight(1f))
                    Spacer(Modifier.width(10.dp))
                    Text("${(v * 100).toInt()}%", style = M.t.label, color = M.c.dim, modifier = Modifier.width(44.dp))
                }
            }
        }
    }
}

