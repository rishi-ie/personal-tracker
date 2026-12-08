package app.mosaic.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.mosaic.core.CheckState
import app.mosaic.core.HabitKind
import app.mosaic.core.stepGoal
import app.mosaic.core.GoalDir
import app.mosaic.core.HabitProgress
import app.mosaic.core.Metric
import app.mosaic.core.Now
import app.mosaic.core.ScheduleKind
import app.mosaic.core.Section
import app.mosaic.core.formatDuration
import app.mosaic.core.key
import app.mosaic.core.minusDays
import app.mosaic.core.plusDays
import app.mosaic.core.setCheck
import app.mosaic.core.tapHabit
import app.mosaic.core.toDate
import app.mosaic.core.toggleRestDay
import app.mosaic.core.weekStart
import app.mosaic.core.addWaterContainer
import app.mosaic.ui.LocalApp
import app.mosaic.ui.LocalData
import app.mosaic.ui.LocalDays
import app.mosaic.ui.Page
import app.mosaic.ui.Route
import app.mosaic.ui.Sheet
import app.mosaic.ui.Tab
import app.mosaic.ui.components.AnimatedNumber
import app.mosaic.ui.components.Bar
import app.mosaic.ui.components.Caption
import app.mosaic.ui.components.Dots
import app.mosaic.ui.components.EmptyNote
import app.mosaic.ui.components.Field
import app.mosaic.ui.components.Group
import app.mosaic.ui.components.Heatmap
import app.mosaic.ui.components.Ic
import app.mosaic.ui.components.Icon
import app.mosaic.ui.components.IconButton
import app.mosaic.ui.components.MCard
import app.mosaic.ui.components.Pill
import app.mosaic.ui.components.Ring
import app.mosaic.ui.components.SectionHeader
import app.mosaic.ui.components.SwipeRow
import app.mosaic.ui.components.fmt1
import app.mosaic.ui.components.fmtInt
import app.mosaic.ui.components.fmtLitres
import app.mosaic.ui.components.pressable
import app.mosaic.ui.components.rememberHaptics
import app.mosaic.ui.theme.M
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate

@Composable
fun TodayScreen() {
    val app = LocalApp.current
    val today = LocalDays.current.today
    val date = app.todayTabDate.let { if (it > today) today else it }
    val h = rememberHaptics()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(start = 20.dp, end = 12.dp, top = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).pressable({ app.todayTabDate = today }, scale = 0.99f)) {
                Text(relativeLabel(date, today).uppercase(), style = M.t.caption, color = M.c.dim)
                Text(longDate(date), style = M.t.title, color = M.c.text)
            }
            IconButton(Ic.Back, bg = M.c.card, size = 38.dp) { h.tick(); app.todayTabDate = date.minusDays(1) }
            Spacer(Modifier.width(8.dp))
            IconButton(Ic.Chevron, bg = M.c.card, size = 38.dp, tint = if (date < today) M.c.text else M.c.faint) {
                if (date < today) { h.tick(); app.todayTabDate = date.plusDays(1) }
            }
        }
        DayContent(date, home = true)
        Spacer(Modifier.height(130.dp))
    }
}

@Composable
fun DayScreen(date: LocalDate) {
    val today = LocalDays.current.today
    Page(longDate(date), relativeLabel(date, today)) {
        DayContent(date, home = false)
    }
}

@Composable
fun DayContent(date: LocalDate, home: Boolean) {
    val data = LocalData.current
    val days = LocalDays.current
    val d = days.day(date)
    Column(Modifier.padding(horizontal = if (home) 16.dp else 0.dp).padding(top = 16.dp)) {
        ScoreCard(date, home)
        val order = data.prefs.sections.filter { it !in data.prefs.hiddenSections }
        order.forEach { s ->
            when (s) {
                Section.GOALS -> GoalsSection(date)
                Section.HABITS -> HabitsSection(d.habits, date)
                Section.CHECKS -> if (d.checks.isNotEmpty()) ChecksSection(d.checks, date)
                Section.HEALTH -> HealthSection(date)
            }
        }
        RestDayRow(date, d.rest)
    }
}

@Composable
private fun ScoreCard(date: LocalDate, home: Boolean) {
    val app = LocalApp.current
    val days = LocalDays.current
    val data = LocalData.current
    val d = days.day(date)
    val streak = remember(days) { days.overallStreak() }
    MCard(Modifier.fillMaxWidth(), padding = 20.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Caption("Day score")
                if (d.score == null) Text("—", style = M.t.display, color = M.c.faint)
                else AnimatedNumber((d.score ?: 0.0) * 100, { "${it.toInt()}%" }, M.t.display, M.c.text)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Icon(Ic.Flame, tint = if (streak.current > 0) M.c.accent else M.c.faint, size = 16.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (streak.current > 0) "${streak.current}-day streak" else "No streak yet",
                        style = M.t.label, color = M.c.text,
                    )
                    Text("  ·  best ${streak.longest}", style = M.t.label, color = M.c.dim)
                }
            }
            Ring((d.score ?: 0.0).toFloat(), M.c.accent, size = 86.dp, stroke = 9.dp)
        }
        if (home) {
            Spacer(Modifier.height(18.dp))
            Box(Modifier.pressable({ app.tab = Tab.History }, scale = 0.99f)) {
                Heatmap(
                    from = days.today.minusDays(7 * 19 + 6),
                    to = days.today,
                    value = { days.value(Metric.Overall, it) },
                    hue = M.c.accent,
                    cell = 12.dp,
                    gap = 3.dp,
                    weekStartsMonday = data.prefs.weekStartsMonday,
                    showMonths = false,
                    showWeekdays = false,
                    selected = date.takeIf { it != days.today },
                    animateKey = "home",
                )
            }
        }
    }
}

// ---------------- habits ----------------

@Composable
private fun HabitsSection(habits: List<HabitProgress>, date: LocalDate) {
    val app = LocalApp.current
    SectionHeader("Habits", action = "Edit") { app.push(Route.Settings(SettingsRoute.Habits)) }
    if (habits.isEmpty()) {
        EmptyNote("No habits scheduled for this day.", action = "Add a habit") { app.push(Route.EditHabit(null)) }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        habits.forEach { HabitRow(it, date) }
    }
}

@Composable
private fun HabitRow(hp: HabitProgress, date: LocalDate) {
    val app = LocalApp.current
    val data = LocalData.current
    val days = LocalDays.current
    val h = rememberHaptics()
    val habit = hp.habit
    val started = data.timers[habit.id]
    var now by remember { mutableLongStateOf(Now.millis()) }
    if (started != null) LaunchedEffect(started) { while (true) { now = Now.millis(); delay(1000) } }
    val running = started != null
    val liveMin = if (running) hp.value + (now - started!!) / 60_000.0 else hp.value
    val liveCompletion = days.completion(habit, liveMin)
    val done = liveCompletion >= 1.0

    val sub = when (habit.kind) {
        HabitKind.BOOL -> if (habit.schedule.kind == ScheduleKind.TIMES_PER_WEEK) "${hp.weekDone}/${habit.schedule.timesPerWeek} this week" else if (done) "Done" else "Tap to complete"
        HabitKind.COUNT -> "${fmt1(hp.value)} / ${fmt1(habit.target)} ${habit.unit}".trim()
        HabitKind.TIMED -> if (running) "Running · ${formatSeconds(((now - started!!) / 1000).toInt())}" else "${fmt1(hp.value)} / ${fmt1(habit.target)} min"
    }
    val tap = {
        app.update { it.tapHabit(habit.id, date) }
        val after = when (habit.kind) {
            HabitKind.BOOL -> if (hp.value >= 1) 0.0 else 1.0
            HabitKind.COUNT -> hp.value + 1
            HabitKind.TIMED -> hp.value
        }
        if (days.completion(habit, after) >= 1.0 && hp.completion < 1.0) h.confirm() else h.tick()
    }
    val bg by animateColorAsState(if (done) M.c.habits.copy(alpha = if (M.c.isDark) 0.12f else 0.14f) else M.c.card)
    MCard(
        Modifier.fillMaxWidth(),
        onClick = tap,
        onLongClick = { h.long(); app.open(Sheet.HabitValue(habit.id, date)) },
        padding = 12.dp,
        color = bg,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ring(liveCompletion.toFloat(), M.c.habits, size = 46.dp, stroke = 4.dp) {
                if (habit.icon.isNotBlank()) Text(habit.icon, style = M.t.headline)
                else Icon(Ic.Check, tint = if (done) M.c.habits else M.c.faint, size = 18.dp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(habit.name, style = M.t.headline, color = M.c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Caption(sub)
            }
            when (habit.kind) {
                HabitKind.BOOL -> CheckCircle(done, M.c.habits)
                HabitKind.COUNT -> Box(Modifier.size(40.dp).clip(CircleShape).background(M.c.raised), contentAlignment = Alignment.Center) {
                    Icon(Ic.Plus, size = 18.dp)
                }
                HabitKind.TIMED -> Box(
                    Modifier.size(40.dp).clip(CircleShape).background(if (running) M.c.habits else M.c.raised),
                    contentAlignment = Alignment.Center,
                ) { Icon(if (running) Ic.Stop else Ic.Play, tint = if (running) Color.Black else M.c.text, size = 16.dp) }
            }
        }
    }
}

@Composable
fun CheckCircle(done: Boolean, color: Color, size: androidx.compose.ui.unit.Dp = 30.dp) {
    val bg by animateColorAsState(if (done) color else Color.Transparent)
    val s by animateFloatAsState(if (done) 1f else 0f)
    Box(
        Modifier.size(size).clip(CircleShape).background(bg).then(if (!done) Modifier.border(1.8.dp, M.c.faint, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (s > 0.01f) Icon(Ic.Check, tint = Color.Black, size = size * 0.6f * s, weight = 2.6f)
    }
}

// ---------------- goals ----------------

@Composable
private fun GoalsSection(date: LocalDate) {
    val app = LocalApp.current
    val days = LocalDays.current
    val h = rememberHaptics()
    val goals = days.goals(date).filter { it.custom != null }
    SectionHeader("Goals", action = if (goals.isEmpty()) null else "Edit") { app.push(Route.Settings(SettingsRoute.Goals)) }
    if (goals.isEmpty()) {
        EmptyNote("Set your own daily targets: steps, pages, coffee, screen time…", action = "Add a goal") { app.push(Route.EditGoal(null)) }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        goals.forEach { gp ->
            val g = gp.custom!!
            val hue = if (gp.over) M.c.bad else M.c.accent
            val bg by animateColorAsState(if (gp.met && g.dir == GoalDir.AT_LEAST) M.c.accent.copy(alpha = if (M.c.isDark) 0.12f else 0.14f) else M.c.card)
            MCard(
                Modifier.fillMaxWidth(),
                onClick = {
                    val before = gp.met
                    app.update { it.stepGoal(g.id, date) }
                    val after = days.goalPart(g, gp.value + g.step) >= 1.0
                    if (!before && after && g.dir == GoalDir.AT_LEAST) h.confirm() else h.tick()
                },
                onLongClick = { h.long(); app.open(Sheet.GoalValue(g.id, date)) },
                padding = 12.dp,
                color = bg,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Ring(gp.progress.toFloat(), hue, size = 46.dp, stroke = 4.dp) {
                        if (g.icon.isNotBlank()) Text(g.icon, style = M.t.headline)
                        else Icon(Ic.Bolt, tint = if (gp.met) hue else M.c.faint, size = 18.dp)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(g.name, style = M.t.headline, color = M.c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Caption("${gp.summary()} · ${gp.status()}", color = if (gp.over) M.c.bad else M.c.dim)
                    }
                    Box(Modifier.size(40.dp).clip(CircleShape).background(M.c.raised), contentAlignment = Alignment.Center) {
                        Icon(Ic.Plus, size = 18.dp)
                    }
                }
            }
        }
    }
}

// ---------------- checks ----------------

@Composable
private fun ChecksSection(checks: List<CheckState>, date: LocalDate) {
    val app = LocalApp.current
    val h = rememberHaptics()
    SectionHeader("Daily checks", action = "Edit") { app.push(Route.Settings(SettingsRoute.Checks)) }
    Group {
        checks.forEachIndexed { i, cs ->
            if (i > 0) Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(M.c.line))
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(cs.check.question, style = M.t.body, color = M.c.text)
                    if (cs.check.auto != null && !cs.manual) Caption(if (cs.answer == null) "Fills in automatically" else "Automatic", color = M.c.faint)
                }
                listOf(true to "Yes", false to "No").forEach { (ans, label) ->
                    val sel = cs.answer == ans
                    val good = ans == cs.check.desiredYes
                    Spacer(Modifier.width(6.dp))
                    Pill(label, selected = sel, color = if (good) M.c.habits else M.c.bad) {
                        if (sel && cs.manual) { h.tick(); app.update { it.setCheck(cs.check.id, date, null) } }
                        else { if (good) h.confirm() else h.tick(); app.update { it.setCheck(cs.check.id, date, ans) } }
                    }
                }
            }
        }
    }
}

// ---------------- health ----------------

@Composable
private fun HealthSection(date: LocalDate) {
    val app = LocalApp.current
    val data = LocalData.current
    val days = LocalDays.current
    val d = days.day(date)
    val g = data.goals
    val h = rememberHaptics()
    SectionHeader("Health")

    // Water gets the full width: it's the thing logged most often.
    MCard(Modifier.fillMaxWidth(), onClick = { app.push(Route.Detail(Metric.Water)) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ring(d.waterMl.toFloat() / g.waterMl, M.c.water, size = 72.dp, stroke = 8.dp) {
                Icon(Ic.Drop, tint = M.c.water, size = 22.dp)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Caption("Water")
                Row(verticalAlignment = Alignment.Bottom) {
                    AnimatedNumber(d.waterMl.toDouble(), { fmtLitres(it) }, M.t.number)
                    Text(" / ${fmtLitres(g.waterMl.toDouble())} L", style = M.t.label, color = M.c.dim, modifier = Modifier.padding(bottom = 4.dp))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            data.prefs.quickContainers.mapNotNull { id -> data.containers.firstOrNull { it.id == id } }.forEach { c ->
                Pill("${c.ml} ml", Modifier.weight(1f), icon = Ic.Plus) {
                    val crossing = d.waterMl < g.waterMl && d.waterMl + c.ml >= g.waterMl
                    if (crossing) h.confirm() else h.tick()
                    app.undoable("Added ${c.ml} ml") { it.addWaterContainer(date, c.id) }
                }
            }
            Pill("Other", icon = Ic.Drop) { app.open(Sheet.Water(date)) }
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        HealthTile(Modifier.weight(1f), "Food", Ic.Food, M.c.food, { app.push(Route.Detail(Metric.Food)) }, { app.open(Sheet.Food(date)) }) {
            Row(verticalAlignment = Alignment.Bottom) {
                AnimatedNumber(d.kcal.toDouble(), { fmtInt(it) }, M.t.number)
                Text(" kcal", style = M.t.caption, color = M.c.dim, modifier = Modifier.padding(bottom = 4.dp))
            }
            Spacer(Modifier.height(8.dp))
            Bar(d.kcal.toFloat() / g.kcal, if (d.kcal > g.kcal) M.c.bad else M.c.food)
            Spacer(Modifier.height(8.dp))
            Caption("${fmt1(d.proteinG)} / ${fmt1(g.proteinG)} g protein")
            Spacer(Modifier.height(6.dp))
            Bar((d.proteinG / g.proteinG).toFloat(), M.c.food)
        }
        HealthTile(Modifier.weight(1f), "Sleep", Ic.Moon, M.c.sleep, { app.push(Route.Detail(Metric.Sleep)) }, { app.open(Sheet.Sleep(date)) }) {
            val sl = d.sleep
            Text(if (sl == null) "—" else formatDuration(sl.durationMin), style = M.t.number, color = if (sl == null) M.c.faint else M.c.text)
            Spacer(Modifier.height(8.dp))
            Bar((sl?.durationMin ?: 0).toFloat() / g.sleepMin, M.c.sleep)
            Spacer(Modifier.height(10.dp))
            if (sl != null) Dots(5, sl.quality, M.c.sleep) else Caption("Tap + to log")
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        HealthTile(Modifier.weight(1f), "Weight", Ic.Scale, M.c.weight, { app.push(Route.Detail(Metric.Weight)) }, { app.open(Sheet.Weight(date)) }) {
            val w = d.weightKg
            val last = days.latestWeight(date)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(if (last == null) "—" else fmt1(last.kg), style = M.t.number, color = if (w == null) M.c.faint else M.c.text)
                Text(" kg", style = M.t.caption, color = M.c.dim, modifier = Modifier.padding(bottom = 4.dp))
            }
            val avg = days.weightAverage(date)
            val prev = days.weightAverage(date.minusDays(7))
            Spacer(Modifier.height(6.dp))
            if (avg != null && prev != null) {
                val diff = avg - prev
                Caption("${if (diff <= 0) "↓" else "↑"} ${fmt1(kotlin.math.abs(diff))} kg this week")
            } else Caption(if (w == null) "Not weighed in" else "Trend after a week")
            g.weightKg?.let { Caption("Goal ${fmt1(it)} kg", color = M.c.faint) }
        }
        HealthTile(Modifier.weight(1f), "Activity", Ic.Bolt, M.c.activity, { app.push(Route.Detail(Metric.Activity)) }, { app.open(Sheet.Activity(date)) }) {
            Row(verticalAlignment = Alignment.Bottom) {
                AnimatedNumber(d.activityMin.toDouble(), { it.toInt().toString() }, M.t.number)
                Text(" min", style = M.t.caption, color = M.c.dim, modifier = Modifier.padding(bottom = 4.dp))
            }
            Spacer(Modifier.height(6.dp))
            if (g.activityMin > 0) { Bar(d.activityMin.toFloat() / g.activityMin, M.c.activity); Spacer(Modifier.height(6.dp)) }
            val latest = days.activityEntries(date).lastOrNull()
            Caption(latest?.let { e -> "${data.activityTypes.firstOrNull { it.id == e.typeId }?.name ?: "Activity"} · ${e.minutes}m" } ?: "Nothing yet")
        }
    }
}

@Composable
private fun HealthTile(
    modifier: Modifier,
    title: String,
    icon: Ic,
    color: Color,
    onClick: () -> Unit,
    onAdd: () -> Unit,
    content: @Composable () -> Unit,
) {
    MCard(modifier.fillMaxHeight(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, tint = color, size = 16.dp)
            Spacer(Modifier.width(6.dp))
            Caption(title, modifier = Modifier.weight(1f))
            Box(Modifier.size(28.dp).clip(CircleShape).background(M.c.raised).pressable(onAdd, scale = 0.88f), contentAlignment = Alignment.Center) {
                Icon(Ic.Plus, size = 14.dp)
            }
        }
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun RestDayRow(date: LocalDate, rest: Boolean) {
    val app = LocalApp.current
    val data = LocalData.current
    val h = rememberHaptics()
    Row(
        Modifier.fillMaxWidth().padding(top = 24.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        Pill(if (rest) "Rest day ✓" else "Mark as rest day", selected = rest, color = M.c.accent) {
            val ws = date.weekStart(data.prefs.weekStartsMonday)
            val weekRests = data.restDays.count { it.toDate().let { d -> d >= ws && d < ws.plusDays(7) } }
            if (!rest && weekRests >= data.score.restDaysPerWeek) {
                app.toast("Rest-day limit reached for this week")
            } else {
                h.tick()
                app.update { it.toggleRestDay(date) }
            }
        }
    }
    Caption(
        "A rest day keeps your streak alive.",
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).wrapContentWidth(Alignment.CenterHorizontally),
        color = M.c.faint,
    )
}

// ---------------- formatting ----------------

fun longDate(d: LocalDate): String =
    "${d.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() }}, ${d.day} ${d.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }}"

fun shortDay(d: LocalDate): String = d.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() }

fun relativeLabel(d: LocalDate, today: LocalDate): String = when (d) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> "${d.year}"
}

fun formatSeconds(s: Int): String {
    val m = s / 60
    val sec = s % 60
    return "${m}:${sec.toString().padStart(2, '0')}"
}
