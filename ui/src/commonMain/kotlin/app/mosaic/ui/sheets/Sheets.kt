package app.mosaic.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.mosaic.core.ActivityEntry
import app.mosaic.core.FoodEntry
import app.mosaic.core.HabitKind
import app.mosaic.core.Meal
import app.mosaic.core.Metric
import app.mosaic.core.Now
import app.mosaic.core.SleepEntry
import app.mosaic.core.WaterEntry
import app.mosaic.core.defaultMinute
import app.mosaic.core.deleteActivity
import app.mosaic.core.deleteFood
import app.mosaic.core.deleteSleep
import app.mosaic.core.deleteWater
import app.mosaic.core.deleteWeight
import app.mosaic.core.formatDuration
import app.mosaic.core.formatMinute
import app.mosaic.core.habitValue
import app.mosaic.core.goalValue
import app.mosaic.core.setGoalValue
import app.mosaic.core.stepGoal
import app.mosaic.core.GoalPeriod
import app.mosaic.core.GoalDir
import app.mosaic.core.key
import app.mosaic.core.newId
import app.mosaic.core.setHabitValue
import app.mosaic.core.setSleep
import app.mosaic.core.setWeight
import app.mosaic.core.upsertActivity
import app.mosaic.core.upsertFood
import app.mosaic.core.upsertWater
import app.mosaic.ui.LocalApp
import app.mosaic.ui.LocalData
import app.mosaic.ui.LocalDays
import app.mosaic.ui.Route
import app.mosaic.ui.Sheet
import app.mosaic.ui.components.Caption
import app.mosaic.ui.components.Dots
import app.mosaic.ui.components.Field
import app.mosaic.ui.components.GhostButton
import app.mosaic.ui.components.Ic
import app.mosaic.ui.components.Icon
import app.mosaic.ui.components.MCard
import app.mosaic.ui.components.Pill
import app.mosaic.ui.components.PrimaryButton
import app.mosaic.ui.components.Stepper
import app.mosaic.ui.components.fmt1
import app.mosaic.ui.components.pressable
import app.mosaic.ui.components.rememberHaptics
import app.mosaic.ui.screens.longDate
import app.mosaic.ui.theme.M
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlin.math.round

@Composable
fun SheetHost() {
    val app = LocalApp.current
    val sheet = app.sheet ?: return
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { state.hide() }.invokeOnCompletion { app.closeSheet() } }
    ModalBottomSheet(
        onDismissRequest = { app.closeSheet() },
        sheetState = state,
        containerColor = M.c.card,
        scrimColor = Color.Black.copy(alpha = 0.55f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(36.dp, 4.dp).clip(CircleShape).background(M.c.faint)) },
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)
                .windowInsetsPadding(WindowInsets.ime).windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 16.dp),
        ) {
            key(sheet) {
                when (sheet) {
                    is Sheet.LogMenu -> LogMenu(sheet.date)
                    is Sheet.Water -> WaterSheet(sheet.date, sheet.editId, close)
                    is Sheet.Food -> FoodSheet(sheet.date, sheet.editId, close)
                    is Sheet.Weight -> WeightSheet(sheet.date, close)
                    is Sheet.Sleep -> SleepSheet(sheet.date, close)
                    is Sheet.Activity -> ActivitySheet(sheet.date, sheet.editId, close)
                    is Sheet.GoalPick -> GoalPickSheet(sheet.date, close)
                    is Sheet.HabitValue -> HabitValueSheet(sheet.habitId, sheet.date, close)
                    is Sheet.GoalValue -> GoalValueSheet(sheet.goalId, sheet.date, close)
                }
            }
        }
    }
}

@Composable
private fun SheetTitle(title: String, date: LocalDate?, trailing: @Composable () -> Unit = {}) {
    val today = LocalDays.current.today
    Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = M.t.title, color = M.c.text)
            if (date != null && date != today) Caption(longDate(date))
        }
        trailing()
    }
}

@Composable
private fun Label(text: String) = Text(text, style = M.t.label, color = M.c.dim, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

// ---------------- log menu ----------------

@Composable
private fun LogMenu(date: LocalDate) {
    val app = LocalApp.current
    val h = rememberHaptics()
    SheetTitle("Log", date)
    val tiles = listOf(
        Triple("Water", Ic.Drop, M.c.water) to Sheet.Water(date),
        Triple("Food", Ic.Food, M.c.food) to Sheet.Food(date),
        Triple("Weight", Ic.Scale, M.c.weight) to Sheet.Weight(date),
        Triple("Sleep", Ic.Moon, M.c.sleep) to Sheet.Sleep(date),
        Triple("Activity", Ic.Bolt, M.c.activity) to Sheet.Activity(date),
        Triple("Goal", Ic.Star, M.c.accent) to Sheet.GoalPick(date),
    )
    tiles.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { (t, target) ->
                val (label, icon, color) = t
                Column(
                    Modifier.weight(1f).pressable({ h.tick(); app.open(target) }, scale = 0.94f).clip(RoundedCornerShape(22.dp))
                        .background(M.c.raised).padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                        Icon(icon, tint = color, size = 22.dp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(label, style = M.t.label, color = M.c.text)
                }
            }
        }
    }
}

// ---------------- water ----------------

@Composable
private fun WaterSheet(date: LocalDate, editId: String?, close: () -> Unit) {
    val app = LocalApp.current
    val data = LocalData.current
    val h = rememberHaptics()
    val existing = editId?.let { id -> data.water.firstOrNull { it.id == id } }
    var drink by remember { mutableStateOf(existing?.drinkId ?: "water") }
    var amount by remember { mutableStateOf((existing?.ml ?: data.containers.firstOrNull()?.ml ?: 250).toString()) }
    var minute by remember { mutableIntStateOf(existing?.minute ?: defaultMinute(date)) }
    SheetTitle(if (existing != null) "Edit drink" else "Water", date) { TimeChip(minute) { minute = it } }

    Label("Drink")
    ChipRow {
        data.drinkTypes.filter { !it.archived }.forEach { d ->
            Pill(d.name + if (d.factor < 1.0) " · ${(d.factor * 100).toInt()}%" else "", selected = drink == d.id, color = M.c.water) { h.tick(); drink = d.id }
        }
    }
    Label("Amount")
    ChipRow {
        data.containers.forEach { c ->
            Pill("${c.ml} ml", selected = amount == c.ml.toString(), color = M.c.water) { h.tick(); amount = c.ml.toString() }
        }
    }
    Spacer(Modifier.height(10.dp))
    Field(amount, { amount = it.filter(Char::isDigit) }, "Custom amount", numeric = true, suffix = "ml")
    Spacer(Modifier.height(20.dp))
    val ml = amount.toIntOrNull() ?: 0
    PrimaryButton(if (existing != null) "Save" else "Add ${if (ml > 0) "$ml ml" else ""}", enabled = ml > 0, color = M.c.water) {
        val e = WaterEntry(existing?.id ?: newId(), existing?.date ?: date.key, minute, drink, ml)
        app.undoable(if (existing != null) "Drink updated" else "Added $ml ml") { it.upsertWater(e) }
        close()
    }
    if (existing != null) DeleteButton { app.undoable("Drink deleted") { it.deleteWater(existing.id) }; close() }
}

// ---------------- food ----------------

@Composable
private fun FoodSheet(date: LocalDate, editId: String?, close: () -> Unit) {
    val app = LocalApp.current
    val data = LocalData.current
    val h = rememberHaptics()
    val existing = editId?.let { id -> data.food.firstOrNull { it.id == id } }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var kcal by remember { mutableStateOf(existing?.kcal?.toString() ?: "") }
    var protein by remember { mutableStateOf(existing?.proteinG?.let { fmt1(it) } ?: "") }
    var minute by remember { mutableIntStateOf(existing?.minute ?: defaultMinute(date)) }
    var meal by remember { mutableStateOf(existing?.meal ?: mealFor(minute)) }
    SheetTitle(if (existing != null) "Edit food" else "Food", date) { TimeChip(minute) { minute = it; if (existing == null) meal = mealFor(it) } }

    Label("Meal")
    ChipRow {
        Meal.entries.forEach { m -> Pill(m.name.lowercase().replaceFirstChar { it.uppercase() }, selected = meal == m, color = M.c.food) { h.tick(); meal = m } }
    }
    Label("What")
    Field(name, { name = it }, "e.g. 2 eggs and toast")
    val suggestions = remember(name, data.savedFoods) {
        val q = name.trim().lowercase()
        data.savedFoods.filter { q.isEmpty() || it.name.lowercase().contains(q) }
            .sortedWith(compareByDescending<app.mosaic.core.SavedFood> { it.uses }.thenByDescending { it.lastUsed }).take(6)
    }
    if (existing == null && suggestions.isNotEmpty() && suggestions.none { it.name == name }) {
        Spacer(Modifier.height(8.dp))
        Caption("Tap to log again", color = M.c.faint)
        Spacer(Modifier.height(6.dp))
        suggestions.forEach { s ->
            Row(
                Modifier.fillMaxWidth().pressable({
                    h.confirm()
                    app.undoable("Logged ${s.name}") { it.upsertFood(FoodEntry(newId(), date.key, minute, meal, s.name, s.kcal, s.proteinG)) }
                    close()
                }, scale = 0.98f).padding(vertical = 10.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(s.name, style = M.t.body, color = M.c.text, modifier = Modifier.weight(1f))
                Caption("${s.kcal} kcal · ${fmt1(s.proteinG)} g")
                Spacer(Modifier.width(10.dp))
                Icon(Ic.Plus, tint = M.c.food, size = 18.dp)
            }
        }
    }
    Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            Text("Calories", style = M.t.label, color = M.c.dim, modifier = Modifier.padding(bottom = 8.dp))
            Field(kcal, { kcal = it.filter(Char::isDigit) }, "0", numeric = true, suffix = "kcal")
        }
        Column(Modifier.weight(1f)) {
            Text("Protein", style = M.t.label, color = M.c.dim, modifier = Modifier.padding(bottom = 8.dp))
            Field(protein, { protein = it.filter { c -> c.isDigit() || c == '.' } }, "0", numeric = true, suffix = "g")
        }
    }
    Spacer(Modifier.height(20.dp))
    val k = kcal.toIntOrNull()
    PrimaryButton(if (existing != null) "Save" else "Add food", enabled = k != null || name.isNotBlank(), color = M.c.food) {
        val e = FoodEntry(existing?.id ?: newId(), existing?.date ?: date.key, minute, meal, name.trim().ifBlank { meal.name.lowercase().replaceFirstChar { it.uppercase() } }, k ?: 0, protein.toDoubleOrNull() ?: 0.0)
        app.undoable(if (existing != null) "Food updated" else "Logged ${e.name}") { it.upsertFood(e) }
        close()
    }
    if (existing != null) DeleteButton { app.undoable("Food deleted") { it.deleteFood(existing.id) }; close() }
}

private fun mealFor(minute: Int): Meal = when (minute / 60) {
    in 4..10 -> Meal.BREAKFAST
    in 11..15 -> Meal.LUNCH
    in 18..22 -> Meal.DINNER
    else -> Meal.SNACK
}

// ---------------- weight ----------------

@Composable
private fun WeightSheet(date: LocalDate, close: () -> Unit) {
    val app = LocalApp.current
    val days = LocalDays.current
    val existing = days.weight(date)
    val start = existing ?: days.latestWeight(date)?.kg ?: 70.0
    var tenths by remember { mutableIntStateOf(round(start * 10).toInt()) }
    var text by remember { mutableStateOf(fmt1(start)) }
    SheetTitle("Weight", date)
    Spacer(Modifier.height(8.dp))
    Stepper(
        "${fmt1(tenths / 10.0)} kg",
        onMinus = { tenths -= 1; text = fmt1(tenths / 10.0) },
        onPlus = { tenths += 1; text = fmt1(tenths / 10.0) },
        style = M.t.display,
    )
    Spacer(Modifier.height(16.dp))
    Field(text, { v -> text = v.filter { it.isDigit() || it == '.' }; text.toDoubleOrNull()?.let { tenths = round(it * 10).toInt() } }, "Type weight", numeric = true, suffix = "kg")
    Spacer(Modifier.height(20.dp))
    PrimaryButton("Save", enabled = tenths > 0, color = M.c.weight) {
        app.undoable("Weight saved") { it.setWeight(date, tenths / 10.0) }
        close()
    }
    if (existing != null) DeleteButton { app.undoable("Weight deleted") { it.deleteWeight(date.key) }; close() }
}

// ---------------- sleep ----------------

@Composable
private fun SleepSheet(date: LocalDate, close: () -> Unit) {
    val app = LocalApp.current
    val days = LocalDays.current
    val existing = days.sleep(date)
    val last = existing ?: days.latestSleep()
    var bed by remember { mutableIntStateOf(last?.bedMinute ?: (23 * 60)) }
    var wake by remember { mutableIntStateOf(last?.wakeMinute ?: (7 * 60)) }
    var quality by remember { mutableIntStateOf(existing?.quality ?: 3) }
    val h = rememberHaptics()
    SheetTitle("Sleep", date)
    Caption("Counted on the day you woke up.")
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TimeCard("Bedtime", bed, Modifier.weight(1f)) { bed = it }
        TimeCard("Woke up", wake, Modifier.weight(1f)) { wake = it }
    }
    val dur = SleepEntry(date.key, bed, wake).durationMin
    Text(formatDuration(dur), style = M.t.display, color = M.c.text, modifier = Modifier.padding(top = 20.dp))
    Caption("of sleep")
    Label("Quality")
    Dots(5, quality, M.c.sleep, size = 34.dp) { h.tick(); quality = it }
    Spacer(Modifier.height(24.dp))
    PrimaryButton("Save", enabled = dur > 0, color = M.c.sleep) {
        app.undoable("Sleep saved") { it.setSleep(SleepEntry(date.key, bed, wake, quality)) }
        close()
    }
    if (existing != null) DeleteButton { app.undoable("Sleep deleted") { it.deleteSleep(date.key) }; close() }
}

// ---------------- activity ----------------

@Composable
private fun ActivitySheet(date: LocalDate, editId: String?, close: () -> Unit) {
    val app = LocalApp.current
    val data = LocalData.current
    val h = rememberHaptics()
    val existing = editId?.let { id -> data.activities.firstOrNull { it.id == id } }
    val types = data.activityTypes.filter { !it.archived }
    var type by remember { mutableStateOf(existing?.typeId ?: types.firstOrNull()?.id ?: "") }
    var minutes by remember { mutableStateOf(existing?.minutes?.toString() ?: "30") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var minute by remember { mutableIntStateOf(existing?.minute ?: defaultMinute(date)) }
    SheetTitle(if (existing != null) "Edit activity" else "Activity", date) { TimeChip(minute) { minute = it } }
    Label("Type")
    ChipRow { types.forEach { t -> Pill(t.name, selected = type == t.id, color = M.c.activity) { h.tick(); type = t.id } } }
    Label("Duration")
    ChipRow { listOf(15, 30, 45, 60, 90).forEach { m -> Pill("$m min", selected = minutes == m.toString(), color = M.c.activity) { h.tick(); minutes = m.toString() } } }
    Spacer(Modifier.height(10.dp))
    Field(minutes, { minutes = it.filter(Char::isDigit) }, "Minutes", numeric = true, suffix = "min")
    Label("Note")
    Field(note, { note = it }, "Optional")
    Spacer(Modifier.height(20.dp))
    val m = minutes.toIntOrNull() ?: 0
    PrimaryButton(if (existing != null) "Save" else "Add activity", enabled = m > 0 && type.isNotEmpty(), color = M.c.activity) {
        app.undoable(if (existing != null) "Activity updated" else "Activity added") {
            it.upsertActivity(ActivityEntry(existing?.id ?: newId(), existing?.date ?: date.key, minute, type, m, note.trim()))
        }
        close()
    }
    if (existing != null) DeleteButton { app.undoable("Activity deleted") { it.deleteActivity(existing.id) }; close() }
}

@Composable
private fun HabitValueSheet(id: String, date: LocalDate, close: () -> Unit) {
    val app = LocalApp.current
    val data = LocalData.current
    val habit = data.habits.firstOrNull { it.id == id } ?: return
    val current = data.habitValue(id, date)
    var v by remember { mutableStateOf(fmt1(current)) }
    SheetTitle(habit.name, date) { if (habit.icon.isNotBlank()) Text(habit.icon, style = M.t.title) }
    when (habit.kind) {
        HabitKind.BOOL -> {
            PrimaryButton(if (current >= 1) "Mark as not done" else "Mark as done", color = M.c.habits) {
                app.update { it.setHabitValue(id, date, if (current >= 1) 0.0 else 1.0) }; close()
            }
        }
        else -> {
            val unit = if (habit.kind == HabitKind.TIMED) "min" else habit.unit.ifBlank { "times" }
            Stepper(
                "${v.ifBlank { "0" }} $unit",
                onMinus = { v = fmt1(((v.toDoubleOrNull() ?: 0.0) - 1).coerceAtLeast(0.0)) },
                onPlus = { v = fmt1((v.toDoubleOrNull() ?: 0.0) + 1) },
            )
            Spacer(Modifier.height(12.dp))
            Field(v, { v = it.filter { c -> c.isDigit() || c == '.' } }, "Value", numeric = true, suffix = unit)
            Caption("Target ${fmt1(habit.target)} $unit", modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(20.dp))
            PrimaryButton("Save", color = M.c.habits) {
                app.update { it.setHabitValue(id, date, v.toDoubleOrNull() ?: 0.0) }; close()
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    GhostButton("View history") { close(); app.push(Route.HabitDetail(id)) }
}

@Composable
private fun GoalPickSheet(date: LocalDate, close: () -> Unit) {
    val app = LocalApp.current
    val days = LocalDays.current
    val h = rememberHaptics()
    val goals = days.goals(date).filter { it.custom != null }
    SheetTitle("Log a goal", date)
    if (goals.isEmpty()) Caption("You haven't added any goals yet.", modifier = Modifier.padding(bottom = 12.dp))
    goals.forEach { gp ->
        val g = gp.custom!!
        Row(
            Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(18.dp)).background(M.c.raised)
                .pressable({ h.tick(); app.open(Sheet.GoalValue(g.id, date)) }, scale = 0.97f).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(g.icon.ifBlank { "•" }, style = M.t.headline, modifier = Modifier.width(34.dp))
            Column(Modifier.weight(1f)) {
                Text(g.name, style = M.t.headline, color = M.c.text)
                Caption(gp.summary())
            }
            Text("+${fmt1(g.step)}", style = M.t.label, color = M.c.accent, modifier = Modifier.clip(CircleShape)
                .pressable({ h.tick(); app.update { it.stepGoal(g.id, date) }; app.toast("${g.name} +${fmt1(g.step)}") })
                .background(M.c.accent.copy(alpha = 0.16f)).padding(horizontal = 12.dp, vertical = 7.dp))
        }
    }
    Spacer(Modifier.height(6.dp))
    GhostButton("New goal") { close(); app.push(Route.EditGoal(null)) }
}

@Composable
private fun GoalValueSheet(id: String, date: LocalDate, close: () -> Unit) {
    val app = LocalApp.current
    val data = LocalData.current
    val goal = data.customGoals.firstOrNull { it.id == id } ?: return
    var v by remember { mutableStateOf(fmt1(data.goalValue(id, date))) }
    val unit = goal.unit.ifBlank { "" }
    SheetTitle(goal.name, date) { if (goal.icon.isNotBlank()) Text(goal.icon, style = M.t.title) }
    Stepper(
        "${v.ifBlank { "0" }} $unit".trim(),
        onMinus = { v = fmt1(((v.toDoubleOrNull() ?: 0.0) - goal.step).coerceAtLeast(0.0)) },
        onPlus = { v = fmt1((v.toDoubleOrNull() ?: 0.0) + goal.step) },
    )
    Spacer(Modifier.height(12.dp))
    Field(v, { v = it.filter { c -> c.isDigit() || c == '.' } }, "Value", numeric = true, suffix = unit.ifBlank { null })
    Caption(
        if (goal.period == GoalPeriod.LONG_TERM) "Logged on this day · total so far ${fmt1(LocalDays.current.goalTotal(id, date))} of ${fmt1(goal.target)} $unit".trim()
        else (if (goal.dir == GoalDir.AT_MOST) "Limit " else "Target ") + "${fmt1(goal.target)} $unit".trim(),
        modifier = Modifier.padding(top = 8.dp),
    )
    Spacer(Modifier.height(20.dp))
    PrimaryButton("Save") { app.update { it.setGoalValue(id, date, v.toDoubleOrNull() ?: 0.0) }; close() }
    Spacer(Modifier.height(10.dp))
    GhostButton("Edit goal") { close(); app.push(Route.EditGoal(id)) }
}

// ---------------- shared bits ----------------

@Composable
private fun DeleteButton(onClick: () -> Unit) {
    Spacer(Modifier.height(10.dp))
    GhostButton("Delete", color = M.c.bad, onClick = onClick)
}

@Composable
fun TimeChip(minute: Int, onChange: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Pill(formatMinute(minute), icon = Ic.Timer) { open = true }
    if (open) TimeDialog(minute, { onChange(it); open = false }) { open = false }
}

@Composable
private fun TimeCard(label: String, minute: Int, modifier: Modifier, onChange: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    MCard(modifier, onClick = { open = true }, color = M.c.raised) {
        Caption(label)
        Text(formatMinute(minute), style = M.t.number, color = M.c.text)
    }
    if (open) TimeDialog(minute, { onChange(it); open = false }) { open = false }
}

@Composable
fun TimeDialog(minute: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(initialHour = minute / 60, initialMinute = minute % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = M.c.card,
        confirmButton = { Text("Done", style = M.t.label, color = M.c.accent, modifier = Modifier.pressable({ onPick(state.hour * 60 + state.minute) }).padding(12.dp)) },
        dismissButton = { Text("Cancel", style = M.t.label, color = M.c.dim, modifier = Modifier.pressable(onDismiss).padding(12.dp)) },
        text = { TimePicker(state) },
    )
}

