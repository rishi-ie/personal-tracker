package app.mosaic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.mosaic.core.ActivityType
import app.mosaic.core.AppData
import app.mosaic.core.AutoSource
import app.mosaic.core.Check
import app.mosaic.core.Component
import app.mosaic.core.Container
import app.mosaic.core.DrinkType
import app.mosaic.core.Habit
import app.mosaic.core.HabitKind
import app.mosaic.core.Schedule
import app.mosaic.core.ScheduleKind
import app.mosaic.core.Section
import app.mosaic.core.ThemeMode
import app.mosaic.core.deleteCheck
import app.mosaic.core.deleteHabit
import app.mosaic.core.deleteSavedFood
import app.mosaic.core.formatDuration
import app.mosaic.core.formatMinute
import app.mosaic.core.key
import app.mosaic.core.move
import app.mosaic.core.newId
import app.mosaic.core.upsertCheck
import app.mosaic.core.upsertHabit
import app.mosaic.ui.LocalApp
import app.mosaic.ui.AppState
import app.mosaic.ui.themeLabel
import app.mosaic.ui.LocalData
import app.mosaic.ui.LocalDays
import app.mosaic.ui.Page
import app.mosaic.ui.Route
import app.mosaic.ui.components.Caption
import app.mosaic.ui.components.Field
import app.mosaic.ui.components.GhostButton
import app.mosaic.ui.components.Group
import app.mosaic.ui.components.Ic
import app.mosaic.ui.components.Icon
import app.mosaic.ui.components.IconButton
import app.mosaic.ui.components.Pill
import app.mosaic.ui.components.PrimaryButton
import app.mosaic.ui.components.SectionHeader
import app.mosaic.ui.components.Segmented
import app.mosaic.ui.components.SettingRow
import app.mosaic.ui.components.Toggle
import app.mosaic.ui.components.Stepper
import app.mosaic.core.Reminders
import app.mosaic.core.Prefs
import app.mosaic.ui.components.fmt1
import app.mosaic.ui.components.fmtLitres
import app.mosaic.ui.components.pressable
import app.mosaic.ui.components.rememberHaptics
import app.mosaic.ui.sheets.TimeDialog
import app.mosaic.ui.theme.Accents
import app.mosaic.ui.theme.M

enum class SettingsRoute(val title: String) {
    Goals("Goals"), Habits("Habits"), Checks("Daily checks"),
    Drinks("Drinks & sizes"), Activities("Activity types"), Foods("Saved foods"), Reminders("Reminders"),
    Appearance("Appearance"), Score("Day score"), Data("Data"),
}

@Composable
fun SettingsRoute.Content() = when (this) {
    SettingsRoute.Goals -> GoalsPage()
    SettingsRoute.Habits -> HabitsPage()
    SettingsRoute.Checks -> ChecksPage()
    SettingsRoute.Drinks -> DrinksPage()
    SettingsRoute.Activities -> ActivitiesPage()
    SettingsRoute.Foods -> FoodsPage()
    SettingsRoute.Reminders -> RemindersPage()
    SettingsRoute.Appearance -> AppearancePage()
    SettingsRoute.Score -> ScorePage()
    SettingsRoute.Data -> DataPage()
}

@Composable
fun YouScreen() {
    val app = LocalApp.current
    val data = LocalData.current
    val g = data.goals
    fun go(r: SettingsRoute) = app.push(Route.Settings(r))
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(start = 20.dp, end = 20.dp, top = 14.dp)) {
            Caption("YOU")
            Text("Settings", style = M.t.title, color = M.c.text)
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            SectionHeader("Tracking")
            Group {
                SettingRow("Goals", subtitle = "${4 + (if (g.activityMin > 0) 1 else 0) + (if (g.weightKg != null) 1 else 0) + data.customGoals.count { !it.archived }} daily targets", onClick = { go(SettingsRoute.Goals) })
                SettingRow("Habits", subtitle = "${data.habits.count { !it.archived }} active", onClick = { go(SettingsRoute.Habits) })
                SettingRow("Daily checks", subtitle = "${data.checks.count { !it.archived }} questions", onClick = { go(SettingsRoute.Checks) })
            }
            SectionHeader("Logging")
            Group {
                SettingRow("Drinks & sizes", onClick = { go(SettingsRoute.Drinks) })
                SettingRow("Activity types", onClick = { go(SettingsRoute.Activities) })
                SettingRow("Saved foods", subtitle = "${data.savedFoods.size} saved", onClick = { go(SettingsRoute.Foods) })
            }
            SectionHeader("App")
            Group {
                SettingRow("Reminders", onClick = { go(SettingsRoute.Reminders) })
                SettingRow("Appearance", subtitle = "${themeLabel(data.prefs.theme)} theme", onClick = { go(SettingsRoute.Appearance) })
                SettingRow("Day score", subtitle = "Good day ≥ ${(data.score.goodDay * 100).toInt()}%", onClick = { go(SettingsRoute.Score) })
                SettingRow("Data", subtitle = "Export & import", onClick = { go(SettingsRoute.Data) })
            }
            Caption("Mosaic · v0.1 · all data stays on this phone", modifier = Modifier.fillMaxWidth().padding(24.dp), color = M.c.faint)
            Spacer(Modifier.height(110.dp))
        }
    }
}

// ---------------- helpers ----------------

@Composable
private fun NumberRow(title: String, value: String, suffix: String, onCommit: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = M.t.body, color = M.c.text, modifier = Modifier.weight(1f))
        Field(text, { text = it.filter { c -> c.isDigit() || c == '.' }; onCommit(text) }, "—", Modifier.width(150.dp), numeric = true, suffix = suffix)
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, subtitle: String? = null, onChange: (Boolean) -> Unit) {
    SettingRow(title, subtitle = subtitle) { Toggle(checked, onChange = onChange) }
}

@Composable
private fun TimeRow(title: String, minute: Int, onChange: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    SettingRow(title) { Pill(formatMinute(minute)) { open = true } }
    if (open) TimeDialog(minute, { onChange(it); open = false }) { open = false }
}

@Composable
private fun Divider() = Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(M.c.line))

private val WEEKDAYS = listOf("M", "T", "W", "T", "F", "S", "S")

@Composable
private fun WeekdayPicker(selected: Set<Int>, onChange: (Set<Int>) -> Unit) {
    val h = rememberHaptics()
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        WEEKDAYS.forEachIndexed { i, n ->
            val d = i + 1
            val sel = d in selected
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(if (sel) M.c.accent else M.c.raised)
                    .pressable({ h.tick(); onChange(if (sel) selected - d else selected + d) }, scale = 0.9f),
                contentAlignment = Alignment.Center,
            ) { Text(n, style = M.t.label, color = if (sel) M.c.onAccent else M.c.dim) }
        }
    }
}

// ---------------- habits ----------------

@Composable
private fun HabitsPage() {
    val app = LocalApp.current
    val data = LocalData.current
    Page("Habits", actions = { IconButton(Ic.Plus, tint = M.c.onAccent, bg = M.c.accent) { app.push(Route.EditHabit(null)) } }) {
        val active = data.habits.filter { !it.archived }
        if (active.isEmpty()) Caption("No habits yet. Tap + to add one.", modifier = Modifier.padding(8.dp))
        Group {
            active.forEachIndexed { i, h ->
                Row(Modifier.fillMaxWidth().pressable({ app.push(Route.HabitDetail(h.id)) }, scale = 0.99f).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(h.icon.ifBlank { "•" }, style = M.t.headline, modifier = Modifier.width(32.dp))
                    Column(Modifier.weight(1f)) {
                        Text(h.name, style = M.t.body, color = M.c.text)
                        Caption(habitSummary(h))
                    }
                    IconButton(Ic.Up, bg = Color.Transparent, size = 34.dp, tint = M.c.dim) { reorderHabit(app, data, h.id, -1) }
                    IconButton(Ic.Down, bg = Color.Transparent, size = 34.dp, tint = M.c.dim) { reorderHabit(app, data, h.id, +1) }
                    IconButton(Ic.Edit, bg = Color.Transparent, size = 34.dp, tint = M.c.dim) { app.push(Route.EditHabit(h.id)) }
                }
                if (i < active.lastIndex) Divider()
            }
        }
        val archived = data.habits.filter { it.archived }
        if (archived.isNotEmpty()) {
            SectionHeader("Archived")
            Group { archived.forEach { h -> SettingRow((h.icon + " " + h.name).trim(), subtitle = "History kept", onClick = { app.push(Route.HabitDetail(h.id)) }) } }
        }
    }
}

private fun reorderHabit(app: AppState, data: AppData, id: String, dir: Int) {
    val i = data.habits.indexOfFirst { it.id == id }
    var j = i + dir
    while (j in data.habits.indices && data.habits[j].archived) j += dir
    if (j in data.habits.indices) app.update { it.copy(habits = it.habits.move(i, j)) }
}

fun habitSummary(h: Habit): String {
    val kind = when (h.kind) {
        HabitKind.BOOL -> "Yes/no"
        HabitKind.COUNT -> "${fmt1(h.target)} ${h.unit}".trim()
        HabitKind.TIMED -> "${fmt1(h.target)} min"
    }
    val sched = when (h.schedule.kind) {
        ScheduleKind.DAILY -> "daily"
        ScheduleKind.WEEKDAYS -> h.schedule.weekdays.sorted().joinToString("") { WEEKDAYS[it - 1] }
        ScheduleKind.TIMES_PER_WEEK -> "${h.schedule.timesPerWeek}×/week"
    }
    return "$kind · $sched" + (h.reminderMinute?.let { " · ⏰ ${formatMinute(it)}" } ?: "")
}

@Composable
fun EditHabitScreen(id: String?) {
    val app = LocalApp.current
    val data = LocalData.current
    val today = LocalDays.current.today
    val existing = id?.let { i -> data.habits.firstOrNull { it.id == i } }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var icon by remember { mutableStateOf(existing?.icon ?: "") }
    var kind by remember { mutableStateOf(existing?.kind ?: HabitKind.BOOL) }
    var target by remember { mutableStateOf(existing?.target?.let { fmt1(it) } ?: "") }
    var unit by remember { mutableStateOf(existing?.unit ?: "") }
    var schedKind by remember { mutableStateOf(existing?.schedule?.kind ?: ScheduleKind.DAILY) }
    var weekdays by remember { mutableStateOf(existing?.schedule?.weekdays ?: setOf(1, 2, 3, 4, 5)) }
    var perWeek by remember { mutableStateOf(existing?.schedule?.timesPerWeek ?: 3) }
    var reminder by remember { mutableStateOf(existing?.reminderMinute) }
    var timeOpen by remember { mutableStateOf(false) }

    Page(if (existing == null) "New habit" else "Edit habit") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Field(icon, { icon = it.take(4) }, "😀", Modifier.width(76.dp))
            Spacer(Modifier.width(10.dp))
            Field(name, { name = it }, "Habit name", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("🧘", "📖", "🏋️", "💪", "🚶", "🏃", "💧", "🥗", "💊", "✍️", "📵", "🛏️", "🧠", "🎸", "🧹").forEach { e ->
                Text(e, style = M.t.headline, modifier = Modifier.clip(CircleShape).background(if (icon == e) M.c.raised else Color.Transparent).pressable({ icon = e }).padding(8.dp))
            }
        }
        SectionHeader("Type")
        Segmented(listOf(HabitKind.BOOL to "Yes / no", HabitKind.COUNT to "Count", HabitKind.TIMED to "Timed"), kind) { kind = it }
        if (kind != HabitKind.BOOL) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(target, { target = it.filter { c -> c.isDigit() || c == '.' } }, "Target", Modifier.weight(1f), numeric = true, suffix = if (kind == HabitKind.TIMED) "min" else null)
                if (kind == HabitKind.COUNT) Field(unit, { unit = it }, "Unit (reps, pages…)", Modifier.weight(1f))
            }
        }
        SectionHeader("Schedule")
        Segmented(listOf(ScheduleKind.DAILY to "Every day", ScheduleKind.WEEKDAYS to "Weekdays", ScheduleKind.TIMES_PER_WEEK to "× per week"), schedKind) { schedKind = it }
        Spacer(Modifier.height(12.dp))
        when (schedKind) {
            ScheduleKind.WEEKDAYS -> WeekdayPicker(weekdays) { weekdays = it }
            ScheduleKind.TIMES_PER_WEEK -> Stepper("$perWeek× a week", { perWeek = (perWeek - 1).coerceAtLeast(1) }, { perWeek = (perWeek + 1).coerceAtMost(7) })
            else -> {}
        }
        SectionHeader("Reminder")
        Group {
            ToggleRow("Remind me", reminder != null) { on -> reminder = if (on) (reminder ?: 9 * 60) else null }
            if (reminder != null) SettingRow("Time") { Pill(formatMinute(reminder!!)) { timeOpen = true } }
        }
        if (timeOpen) TimeDialog(reminder ?: 540, { reminder = it; timeOpen = false }) { timeOpen = false }
        Spacer(Modifier.height(24.dp))
        val t = target.toDoubleOrNull()
        val valid = name.isNotBlank() && (kind == HabitKind.BOOL || (t != null && t > 0)) && (schedKind != ScheduleKind.WEEKDAYS || weekdays.isNotEmpty())
        PrimaryButton("Save habit", enabled = valid) {
            val h = Habit(
                id = existing?.id ?: newId(),
                name = name.trim(),
                icon = icon.trim(),
                kind = kind,
                target = if (kind == HabitKind.BOOL) 1.0 else t ?: 1.0,
                unit = if (kind == HabitKind.COUNT) unit.trim() else if (kind == HabitKind.TIMED) "min" else "",
                schedule = Schedule(schedKind, weekdays, perWeek),
                reminderMinute = reminder,
                archived = existing?.archived ?: false,
                createdOn = existing?.createdOn ?: today.key,
            )
            app.update { it.upsertHabit(h) }
            app.pop()
        }
        if (existing != null) {
            Spacer(Modifier.height(10.dp))
            GhostButton("Delete habit and its history", color = M.c.bad) {
                app.pop()
                app.undoable("Habit deleted") { it.deleteHabit(existing.id) }
            }
        }
    }
}

// ---------------- checks ----------------

@Composable
private fun ChecksPage() {
    val app = LocalApp.current
    val data = LocalData.current
    var draft by remember { mutableStateOf("") }
    Page("Daily checks", "Quick yes/no questions for every day") {
        data.checks.forEach { c ->
            Group(Modifier.padding(bottom = 10.dp)) {
                Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(c.question, style = M.t.body, color = M.c.text, modifier = Modifier.weight(1f))
                    IconButton(Ic.Trash, bg = Color.Transparent, tint = M.c.dim, size = 36.dp) { app.undoable("Check deleted") { it.deleteCheck(c.id) } }
                }
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Caption("Good answer", modifier = Modifier.weight(1f))
                    Pill("Yes", selected = c.desiredYes, color = M.c.habits) { app.update { it.upsertCheck(c.copy(desiredYes = true)) } }
                    Spacer(Modifier.width(6.dp))
                    Pill("No", selected = !c.desiredYes, color = M.c.habits) { app.update { it.upsertCheck(c.copy(desiredYes = false)) } }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Caption("Auto:")
                    (listOf<AutoSource?>(null) + AutoSource.entries).forEach { src ->
                        Pill(autoLabel(src), selected = c.auto == src, color = M.c.accent) { app.update { it.upsertCheck(c.copy(auto = src)) } }
                    }
                }
            }
        }
        Field(draft, { draft = it }, "New question, e.g. Ate sugar?", onDone = {
            if (draft.isNotBlank()) { app.update { it.upsertCheck(Check(newId(), draft.trim())) }; draft = "" }
        })
        Spacer(Modifier.height(10.dp))
        PrimaryButton("Add check", enabled = draft.isNotBlank()) { app.update { it.upsertCheck(Check(newId(), draft.trim())) }; draft = "" }
    }
}

private fun autoLabel(s: AutoSource?) = when (s) {
    null -> "Off"
    AutoSource.WATER_GOAL -> "Water goal"
    AutoSource.WEIGHED_IN -> "Weighed in"
    AutoSource.PROTEIN_GOAL -> "Protein goal"
    AutoSource.SLEEP_GOAL -> "Sleep goal"
    AutoSource.CALORIES_UNDER -> "Under kcal"
}

// ---------------- routine ----------------

// ---------------- drinks ----------------

@Composable
private fun DrinksPage() {
    val app = LocalApp.current
    val data = LocalData.current
    var drink by remember { mutableStateOf("") }
    var ml by remember { mutableStateOf("") }
    Page("Drinks & sizes") {
        SectionHeader("Drinks")
        Caption("Hydration % is how much of each drink counts toward your water goal.", modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        Group {
            data.drinkTypes.filter { !it.archived }.forEach { d ->
                Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(d.name, style = M.t.body, color = M.c.text, modifier = Modifier.weight(1f))
                    IconButton(Ic.Minus, size = 32.dp) { app.update { it.copy(drinkTypes = it.drinkTypes.map { x -> if (x.id == d.id) x.copy(factor = (x.factor - 0.05).coerceAtLeast(0.0)) else x }) } }
                    Text("${(d.factor * 100).toInt()}%", style = M.t.label, color = M.c.text, modifier = Modifier.width(52.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    IconButton(Ic.Plus, size = 32.dp) { app.update { it.copy(drinkTypes = it.drinkTypes.map { x -> if (x.id == d.id) x.copy(factor = (x.factor + 0.05).coerceAtMost(1.5)) else x }) } }
                    if (d.id != "water") IconButton(Ic.Trash, bg = Color.Transparent, tint = M.c.dim, size = 34.dp) {
                        app.undoable("${d.name} removed") { it.copy(drinkTypes = it.drinkTypes.map { x -> if (x.id == d.id) x.copy(archived = true) else x }) }
                    } else Spacer(Modifier.width(34.dp))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Field(drink, { drink = it }, "Add a drink, e.g. Milk", onDone = {
            if (drink.isNotBlank()) { app.update { it.copy(drinkTypes = it.drinkTypes + DrinkType(newId(), drink.trim(), 1.0)) }; drink = "" }
        })
        SectionHeader("Sizes")
        Caption("Star two sizes for the one-tap buttons on Today, the widget and reminders.", modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        Group {
            data.containers.sortedBy { it.ml }.forEach { c ->
                val fav = c.id in data.prefs.quickContainers
                Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${c.ml} ml", style = M.t.body, color = M.c.text, modifier = Modifier.weight(1f))
                    IconButton(Ic.Star, bg = Color.Transparent, tint = if (fav) M.c.accent else M.c.faint, size = 36.dp) {
                        app.update {
                            val q = it.prefs.quickContainers
                            val next = if (fav) q - c.id else (q + c.id).takeLast(2)
                            it.copy(prefs = it.prefs.copy(quickContainers = next))
                        }
                    }
                    IconButton(Ic.Trash, bg = Color.Transparent, tint = M.c.dim, size = 36.dp) {
                        app.undoable("Size removed") { it.copy(containers = it.containers - c, prefs = it.prefs.copy(quickContainers = it.prefs.quickContainers - c.id)) }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Field(ml, { ml = it.filter(Char::isDigit) }, "Add a size", numeric = true, suffix = "ml", onDone = {
            ml.toIntOrNull()?.takeIf { it > 0 }?.let { n -> app.update { it.copy(containers = it.containers + Container(newId(), n)) } }; ml = ""
        })
    }
}

// ---------------- activities / foods ----------------

@Composable
private fun ActivitiesPage() {
    val app = LocalApp.current
    val data = LocalData.current
    var draft by remember { mutableStateOf("") }
    Page("Activity types") {
        Group {
            data.activityTypes.filter { !it.archived }.forEach { t ->
                Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(t.name, style = M.t.body, color = M.c.text, modifier = Modifier.weight(1f))
                    IconButton(Ic.Trash, bg = Color.Transparent, tint = M.c.dim, size = 36.dp) {
                        app.undoable("${t.name} removed") { it.copy(activityTypes = it.activityTypes.map { x -> if (x.id == t.id) x.copy(archived = true) else x }) }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Field(draft, { draft = it }, "Add a type, e.g. Swimming", onDone = {
            if (draft.isNotBlank()) { app.update { it.copy(activityTypes = it.activityTypes + ActivityType(newId(), draft.trim())) }; draft = "" }
        })
    }
}

@Composable
private fun FoodsPage() {
    val app = LocalApp.current
    val data = LocalData.current
    Page("Saved foods", "Remembered automatically when you log food") {
        if (data.savedFoods.isEmpty()) Caption("Foods you log show up here for one-tap re-logging.", modifier = Modifier.padding(8.dp))
        Group {
            data.savedFoods.sortedByDescending { it.uses }.forEach { f ->
                Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(f.name, style = M.t.body, color = M.c.text)
                        Caption("${f.kcal} kcal · ${fmt1(f.proteinG)} g protein · used ${f.uses}×")
                    }
                    IconButton(Ic.Trash, bg = Color.Transparent, tint = M.c.dim, size = 36.dp) { app.undoable("Removed ${f.name}") { it.deleteSavedFood(f.name) } }
                }
            }
        }
    }
}

// ---------------- reminders ----------------

@Composable
private fun RemindersPage() {
    val app = LocalApp.current
    val r = LocalData.current.reminders
    fun set(f: (Reminders) -> Reminders) = app.update { it.copy(reminders = f(it.reminders)) }
    Page("Reminders") {
        GhostButton("Allow notifications") { app.platform.requestNotifications() }
        SectionHeader("Water")
        Group {
            ToggleRow("Water reminders", r.waterOn, "With +ml buttons right in the notification") { v -> set { it.copy(waterOn = v) } }
            if (r.waterOn) {
                NumberRow("Every", r.waterEveryMin.toString(), "min") { v -> v.toIntOrNull()?.takeIf { it >= 15 }?.let { n -> set { it.copy(waterEveryMin = n) } } }
                TimeRow("From", r.waterStart) { m -> set { it.copy(waterStart = m) } }
                TimeRow("Until", r.waterEnd) { m -> set { it.copy(waterEnd = m) } }
                ToggleRow("Smart", r.waterSmart, "Skip when you're on pace") { v -> set { it.copy(waterSmart = v) } }
            }
        }
        SectionHeader("Daily")
        Group {
            ToggleRow("Morning plan", r.morningOn, "What's on today") { v -> set { it.copy(morningOn = v) } }
            if (r.morningOn) TimeRow("Time", r.morningMinute) { m -> set { it.copy(morningMinute = m) } }
            ToggleRow("Evening nudge", r.eveningOn, "Only if something is unlogged") { v -> set { it.copy(eveningOn = v) } }
            if (r.eveningOn) TimeRow("Time", r.eveningMinute) { m -> set { it.copy(eveningMinute = m) } }
            ToggleRow("Habit reminders", r.habitsOn, "Set a time on each habit") { v -> set { it.copy(habitsOn = v) } }
        }
    }
}

// ---------------- appearance ----------------

@Composable
private fun AppearancePage() {
    val app = LocalApp.current
    val p = LocalData.current.prefs
    fun set(f: (Prefs) -> Prefs) = app.update { it.copy(prefs = f(it.prefs)) }
    Page("Appearance") {
        SectionHeader("Theme")
        Segmented(listOf(ThemeMode.DARK to "Dark", ThemeMode.LIGHT to "Light", ThemeMode.SYSTEM to "System"), p.theme) { t -> set { it.copy(theme = t) } }
        SectionHeader("Accent")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Accents.forEach { (_, v) ->
                val sel = p.accent == v
                Box(
                    Modifier.size(42.dp).clip(CircleShape).background(Color(v))
                        .then(if (sel) Modifier.border(3.dp, M.c.text, CircleShape) else Modifier)
                        .pressable({ set { it.copy(accent = v) } }, scale = 0.9f),
                )
            }
        }
        SectionHeader("Feel")
        Group {
            ToggleRow("Haptics", p.haptics) { v -> set { it.copy(haptics = v) } }
            ToggleRow("Reduce motion", p.reduceMotion) { v -> set { it.copy(reduceMotion = v) } }
            ToggleRow("Week starts Monday", p.weekStartsMonday) { v -> set { it.copy(weekStartsMonday = v) } }
        }
        SectionHeader("Today layout")
        Group {
            p.sections.forEachIndexed { i, s ->
                Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(sectionName(s), style = M.t.body, color = M.c.text, modifier = Modifier.weight(1f))
                    IconButton(Ic.Up, bg = Color.Transparent, tint = M.c.dim, size = 34.dp) { set { it.copy(sections = it.sections.move(i, i - 1)) } }
                    IconButton(Ic.Down, bg = Color.Transparent, tint = M.c.dim, size = 34.dp) { set { it.copy(sections = it.sections.move(i, i + 1)) } }
                    Spacer(Modifier.width(6.dp))
                    Toggle(s !in p.hiddenSections) { on -> set { it.copy(hiddenSections = if (on) it.hiddenSections - s else it.hiddenSections + s) } }
                }
            }
        }
    }
}

private fun sectionName(s: Section) = when (s) {
    Section.GOALS -> "Goals"; Section.HABITS -> "Habits"; Section.CHECKS -> "Daily checks"; Section.HEALTH -> "Health"
}

// ---------------- score ----------------

@Composable
private fun ScorePage() {
    val app = LocalApp.current
    val sp = LocalData.current.score
    Page("Day score", "How each day's square gets its colour") {
        MCardSimple {
            Text("Good day at ${(sp.goodDay * 100).toInt()}%", style = M.t.headline, color = M.c.text)
            Caption("Days at or above this keep your overall streak going.")
            MSlider(sp.goodDay.toFloat(), 0.1f..1f) { v -> app.update { it.copy(score = it.score.copy(goodDay = (kotlin.math.round(v * 20) / 20.0))) } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Rest days per week", style = M.t.body, color = M.c.text, modifier = Modifier.weight(1f))
                IconButton(Ic.Minus, size = 34.dp) { app.update { it.copy(score = it.score.copy(restDaysPerWeek = (sp.restDaysPerWeek - 1).coerceAtLeast(0))) } }
                Text("${sp.restDaysPerWeek}", style = M.t.label, color = M.c.text, modifier = Modifier.width(36.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                IconButton(Ic.Plus, size = 34.dp) { app.update { it.copy(score = it.score.copy(restDaysPerWeek = (sp.restDaysPerWeek + 1).coerceAtMost(3))) } }
            }
        }
        SectionHeader("Weights")
        Caption("0 leaves a part out. Higher counts more.", modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        MCardSimple {
            Component.entries.forEach { c ->
                val w = sp.weights[c] ?: 1.0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (c == Component.GOALS) "My goals" else c.name.lowercase().replaceFirstChar { it.uppercase() }, style = M.t.body, color = M.c.text, modifier = Modifier.width(96.dp))
                    MSlider(w.toFloat(), 0f..3f, Modifier.weight(1f)) { v ->
                        app.update { it.copy(score = it.score.copy(weights = it.score.weights + (c to (kotlin.math.round(v * 2) / 2.0)))) }
                    }
                    Text(fmt1(w), style = M.t.label, color = M.c.dim, modifier = Modifier.width(34.dp))
                }
            }
        }
    }
}

@Composable
private fun MCardSimple(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(22.dp)).background(M.c.card).padding(16.dp)) { content() }
}

@Composable
private fun MSlider(value: Float, range: ClosedFloatingPointRange<Float>, modifier: Modifier = Modifier, onChange: (Float) -> Unit) {
    Slider(
        value = value, onValueChange = onChange, valueRange = range, modifier = modifier,
        colors = SliderDefaults.colors(thumbColor = M.c.accent, activeTrackColor = M.c.accent, inactiveTrackColor = M.c.raised),
    )
}

// ---------------- data ----------------

@Composable
private fun DataPage() {
    val app = LocalApp.current
    val data = LocalData.current
    Page("Data", "Everything lives in one file on this phone") {
        MCardSimple {
            Caption("Since ${data.firstDay ?: "today"}")
            Text(
                "${data.water.size} drinks · ${data.food.size} meals · ${data.weight.size} weigh-ins · ${data.sleep.size} nights · ${data.activities.size} activities",
                style = M.t.body, color = M.c.text,
            )
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Export backup (JSON)") { app.platform.exportData(app.store.exportJson()) }
        Spacer(Modifier.height(10.dp))
        GhostButton("Import backup…") {
            app.platform.importData { text ->
                val before = app.store.data.value
                if (app.store.importJson(text)) app.offerUndo("Backup imported", before) else app.toast("That file isn't a Mosaic backup")
            }
        }
        Caption("Importing replaces everything currently in the app.", modifier = Modifier.padding(12.dp), color = M.c.faint)
    }
}
