package app.mosaic.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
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
import app.mosaic.core.CustomGoal
import app.mosaic.core.GoalDir
import app.mosaic.core.GoalPeriod
import app.mosaic.core.toDate
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import app.mosaic.core.GoalKind
import app.mosaic.core.GoalProgress
import app.mosaic.core.deleteGoal
import app.mosaic.core.formatDuration
import app.mosaic.core.key
import app.mosaic.core.move
import app.mosaic.core.newId
import app.mosaic.core.num1
import app.mosaic.core.upsertGoal
import app.mosaic.ui.LocalApp
import app.mosaic.ui.LocalData
import app.mosaic.ui.LocalDays
import app.mosaic.ui.Page
import app.mosaic.ui.Route
import app.mosaic.ui.components.Bar
import app.mosaic.ui.components.Caption
import app.mosaic.ui.components.EmptyNote
import app.mosaic.ui.components.Field
import app.mosaic.ui.components.GhostButton
import app.mosaic.ui.components.Group
import app.mosaic.ui.components.Ic
import app.mosaic.ui.components.Icon
import app.mosaic.ui.components.IconButton
import app.mosaic.ui.components.PrimaryButton
import app.mosaic.ui.components.SectionHeader
import app.mosaic.ui.components.Segmented
import app.mosaic.ui.components.Stepper
import app.mosaic.ui.components.pressable
import app.mosaic.ui.components.rememberHaptics
import app.mosaic.ui.theme.M

private val BUILT_IN = listOf("water", "protein", "kcal", "sleep", "activity", "weight")

@Composable
internal fun GoalsPage() {
    val app = LocalApp.current
    val data = LocalData.current
    val days = LocalDays.current
    val today = days.goals(days.today)
    val g = data.goals
    Page("Goals", "Drive the rings, widgets and day score", actions = {
        IconButton(Ic.Plus, tint = M.c.onAccent, bg = M.c.accent) { app.push(Route.EditGoal(null)) }
    }) {
        SectionHeader("Daily targets")
        Group {
            today.filter { it.custom == null }.forEachIndexed { i, gp ->
                if (i > 0) GoalDivider()
                GoalRow(gp) { app.push(Route.EditGoal(gp.key)) }
            }
        }
        SectionHeader("Your goals")
        val custom = today.filter { it.custom != null }
        if (custom.isEmpty()) {
            EmptyNote("Track anything with a daily number: steps, pages, coffee, screen time.", action = "Add a goal") { app.push(Route.EditGoal(null)) }
        } else Group {
            custom.forEachIndexed { i, gp ->
                if (i > 0) GoalDivider()
                GoalRow(gp, reorder = { dir ->
                    val idx = data.customGoals.indexOfFirst { it.id == gp.custom!!.id }
                    app.update { it.copy(customGoals = it.customGoals.move(idx, idx + dir)) }
                }) { app.push(Route.EditGoal(gp.custom!!.id)) }
            }
        }
        val optional = buildList {
            if (g.activityMin <= 0) add("activity" to "Active minutes")
            if (g.weightKg == null) add("weight" to "Goal weight")
        }
        if (optional.isNotEmpty()) {
            SectionHeader("Add a built-in goal")
            Group {
                optional.forEachIndexed { i, (key, label) ->
                    if (i > 0) GoalDivider()
                    Row(
                        Modifier.fillMaxWidth().pressable({ app.push(Route.EditGoal(key)) }, scale = 0.99f).padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(28.dp).clip(CircleShape).background(M.c.raised), contentAlignment = Alignment.Center) { Icon(Ic.Plus, size = 14.dp) }
                        Spacer(Modifier.width(12.dp))
                        Text(label, style = M.t.body, color = M.c.text)
                    }
                }
            }
        }
        Caption("Goals you meet fill in your mosaic. Widgets update as soon as you change one.", modifier = Modifier.padding(12.dp), color = M.c.faint)
    }
}

@Composable
private fun GoalDivider() = Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(M.c.line))

@Composable
private fun GoalRow(gp: GoalProgress, reorder: ((Int) -> Unit)? = null, onClick: () -> Unit) {
    val hue = goalHue(gp)
    Row(
        Modifier.fillMaxWidth().pressable(onClick, scale = 0.99f).padding(start = 16.dp, end = if (reorder != null) 6.dp else 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(gp.icon.ifBlank { "•" }, style = M.t.headline, modifier = Modifier.width(34.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(gp.name, style = M.t.body, color = M.c.text, modifier = Modifier.weight(1f))
                Text(targetLabel(gp), style = M.t.label, color = M.c.dim)
            }
            Spacer(Modifier.height(6.dp))
            Bar(gp.progress.toFloat(), if (gp.over) M.c.bad else hue, height = 4.dp)
        }
        if (reorder != null) {
            Spacer(Modifier.width(4.dp))
            IconButton(Ic.Up, bg = Color.Transparent, size = 32.dp, tint = M.c.dim) { reorder(-1) }
            IconButton(Ic.Down, bg = Color.Transparent, size = 32.dp, tint = M.c.dim) { reorder(1) }
        } else {
            Spacer(Modifier.width(10.dp))
            Icon(Ic.Chevron, tint = M.c.faint, size = 16.dp)
        }
    }
}

@Composable
internal fun goalHue(gp: GoalProgress): Color = when (gp.kind) {
    GoalKind.WATER -> M.c.water
    GoalKind.CALORIES, GoalKind.PROTEIN -> M.c.food
    GoalKind.SLEEP -> M.c.sleep
    GoalKind.WEIGHT -> M.c.weight
    GoalKind.ACTIVITY -> M.c.activity
    GoalKind.CUSTOM -> M.c.accent
}

private fun targetLabel(gp: GoalProgress): String {
    if (gp.longTerm) return "${gp.valueText()} / ${gp.targetText()} ${gp.unit}".trim()
    val prefix = if (gp.dir == GoalDir.AT_MOST) "≤ " else ""
    return when (gp.kind) {
        GoalKind.WATER -> "${gp.targetText()} L"
        GoalKind.SLEEP -> gp.targetText()
        GoalKind.WEIGHT -> "${gp.targetText()} kg"
        GoalKind.CALORIES -> "≤ ${gp.targetText()} kcal"
        else -> prefix + "${gp.targetText()} ${gp.unit}".trim()
    }
}

// ---------------- editor ----------------

private data class Preset(
    val icon: String, val name: String, val unit: String, val target: Double, val dir: GoalDir, val step: Double,
    val period: GoalPeriod = GoalPeriod.DAILY, val months: Int? = null,
)

private val PRESETS = listOf(
    Preset("💪", "Push-ups", "reps", 50.0, GoalDir.AT_LEAST, 10.0),
    Preset("🚶", "Steps", "steps", 10000.0, GoalDir.AT_LEAST, 1000.0),
    Preset("📖", "Pages read", "pages", 20.0, GoalDir.AT_LEAST, 5.0),
    Preset("☕", "Coffee", "cups", 2.0, GoalDir.AT_MOST, 1.0),
    Preset("📱", "Screen time", "min", 120.0, GoalDir.AT_MOST, 15.0),
    Preset("🧘", "Mindful minutes", "min", 10.0, GoalDir.AT_LEAST, 5.0),
    Preset("🍬", "Sugar", "g", 25.0, GoalDir.AT_MOST, 5.0),
    Preset("📚", "Books", "books", 12.0, GoalDir.AT_LEAST, 1.0, GoalPeriod.LONG_TERM, 12),
    Preset("🏃", "Run 100 km", "km", 100.0, GoalDir.AT_LEAST, 5.0, GoalPeriod.LONG_TERM, 3),
    Preset("💪", "10,000 push-ups", "reps", 10000.0, GoalDir.AT_LEAST, 50.0, GoalPeriod.LONG_TERM, 6),
)

@Composable
fun EditGoalScreen(key: String?) {
    if (key != null && key in BUILT_IN) BuiltInGoalEditor(key) else CustomGoalEditor(key)
}

@Composable
private fun BuiltInGoalEditor(key: String) {
    val app = LocalApp.current
    val g = LocalData.current.goals
    val h = rememberHaptics()
    // Everything is edited in the unit people think in: litres, hours, kg.
    val (title, unit, step, initial) = when (key) {
        "water" -> Quad4("Water", "L", 0.25, g.waterMl / 1000.0)
        "protein" -> Quad4("Protein", "g", 5.0, g.proteinG)
        "kcal" -> Quad4("Calories (max)", "kcal", 50.0, g.kcal.toDouble())
        "sleep" -> Quad4("Sleep", "hours", 0.25, g.sleepMin / 60.0)
        "activity" -> Quad4("Active minutes", "min", 5.0, g.activityMin.toDouble().takeIf { it > 0 } ?: 30.0)
        else -> Quad4("Goal weight", "kg", 0.5, g.weightKg ?: (LocalDays.current.latestWeight()?.kg ?: 70.0))
    }
    var text by remember { mutableStateOf(num1(initial)) }
    val v = text.toDoubleOrNull()
    val hint = when (key) {
        "water" -> "Daily water, counting each drink by its hydration %."
        "protein" -> "Protein to reach each day."
        "kcal" -> "Calories to stay under each day."
        "sleep" -> "Sleep to get each night."
        "activity" -> "Minutes of logged activity per day."
        else -> "The weight you're working towards. Progress is measured from your first weigh-in."
    }
    Page(title, hint) {
        Spacer(Modifier.height(8.dp))
        Stepper(
            "${text.ifBlank { "0" }} $unit" + if (key == "sleep") "  (${formatDuration(((v ?: 0.0) * 60).toInt())})" else "",
            onMinus = { h.tick(); text = num1(((v ?: 0.0) - step).coerceAtLeast(0.0)) },
            onPlus = { h.tick(); text = num1((v ?: 0.0) + step) },
        )
        Spacer(Modifier.height(12.dp))
        Field(text, { text = it.filter { c -> c.isDigit() || c == '.' } }, "Target", numeric = true, suffix = unit)
        Spacer(Modifier.height(24.dp))
        PrimaryButton("Save goal", enabled = v != null && v > 0) {
            val n = v!!
            app.update {
                it.copy(goals = when (key) {
                    "water" -> it.goals.copy(waterMl = (n * 1000).toInt())
                    "protein" -> it.goals.copy(proteinG = n)
                    "kcal" -> it.goals.copy(kcal = n.toInt())
                    "sleep" -> it.goals.copy(sleepMin = (n * 60).toInt())
                    "activity" -> it.goals.copy(activityMin = n.toInt())
                    else -> it.goals.copy(weightKg = n)
                })
            }
            app.pop()
        }
        if ((key == "activity" && g.activityMin > 0) || (key == "weight" && g.weightKg != null)) {
            Spacer(Modifier.height(10.dp))
            GhostButton("Remove this goal", color = M.c.bad) {
                app.pop()
                app.undoable("Goal removed") {
                    it.copy(goals = if (key == "activity") it.goals.copy(activityMin = 0) else it.goals.copy(weightKg = null))
                }
            }
        }
    }
}

private data class Quad4(val a: String, val b: String, val c: Double, val d: Double)

@Composable
private fun CustomGoalEditor(id: String?) {
    val app = LocalApp.current
    val data = LocalData.current
    val today = LocalDays.current.today
    val existing = id?.let { i -> data.customGoals.firstOrNull { it.id == i } }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var icon by remember { mutableStateOf(existing?.icon ?: "") }
    var unit by remember { mutableStateOf(existing?.unit ?: "") }
    var target by remember { mutableStateOf(existing?.target?.let { num1(it) } ?: "") }
    var step by remember { mutableStateOf(existing?.step?.let { num1(it) } ?: "1") }
    var dir by remember { mutableStateOf(existing?.dir ?: GoalDir.AT_LEAST) }
    var period by remember { mutableStateOf(existing?.period ?: GoalPeriod.DAILY) }
    var deadline by remember { mutableStateOf(existing?.deadline?.toDate()) }
    var picking by remember { mutableStateOf(false) }
    val longTerm = period == GoalPeriod.LONG_TERM

    Page(if (existing == null) "New goal" else "Edit goal") {
        Segmented(listOf(GoalPeriod.DAILY to "Daily target", GoalPeriod.LONG_TERM to "Long-term goal"), period) { period = it }
        Caption(
            if (longTerm) "Adds up over time toward one total, like 10,000 push-ups or 12 books."
            else "Starts fresh every day, like 50 push-ups a day.",
            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 12.dp),
        )
        if (existing == null) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PRESETS.filter { it.period == period }.forEach { p ->
                    val sel = name == p.name
                    Row(
                        Modifier.clip(CircleShape).background(if (sel) M.c.accent else M.c.raised)
                            .pressable({
                                name = p.name; icon = p.icon; unit = p.unit; target = num1(p.target); step = num1(p.step); dir = p.dir
                                deadline = p.months?.let { today.plus(DatePeriod(months = it)) }
                            })
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(p.icon, style = M.t.label)
                        Spacer(Modifier.width(6.dp))
                        Text(p.name, style = M.t.label, color = if (sel) M.c.onAccent else M.c.text)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Field(icon, { icon = it.take(4) }, "🎯", Modifier.width(76.dp))
            Spacer(Modifier.width(10.dp))
            Field(name, { name = it }, "Goal name", Modifier.weight(1f))
        }
        if (longTerm) {
            SectionHeader("Reach a total of")
        } else {
            SectionHeader("Each day, aim for")
            Segmented(listOf(GoalDir.AT_LEAST to "At least", GoalDir.AT_MOST to "At most"), dir) { dir = it }
            Spacer(Modifier.height(10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(target, { target = it.filter { c -> c.isDigit() || c == '.' } }, if (longTerm) "Total" else "Target", Modifier.weight(1f), numeric = true)
            Field(unit, { unit = it.take(12) }, "Unit (reps, km…)", Modifier.weight(1f))
        }
        if (longTerm) {
            SectionHeader("By")
            val endOfYear = LocalDate(today.year, 12, 31)
            val options = listOf<Pair<String, LocalDate?>>(
                "No deadline" to null,
                "1 month" to today.plus(DatePeriod(months = 1)),
                "3 months" to today.plus(DatePeriod(months = 3)),
                "6 months" to today.plus(DatePeriod(months = 6)),
                "End of year" to endOfYear,
            )
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { (label, date) ->
                    val sel = deadline == date
                    Text(
                        label, style = M.t.label, color = if (sel) M.c.onAccent else M.c.text,
                        modifier = Modifier.clip(CircleShape).background(if (sel) M.c.accent else M.c.raised)
                            .pressable({ deadline = date }).padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
                val custom = deadline != null && options.none { it.second == deadline }
                Text(
                    "Pick a date…", style = M.t.label, color = if (custom) M.c.onAccent else M.c.text,
                    modifier = Modifier.clip(CircleShape).background(if (custom) M.c.accent else M.c.raised)
                        .pressable({ picking = true }).padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
            deadline?.let { d ->
                val n = today.daysUntil(d)
                val t = target.toDoubleOrNull()
                Caption(
                    "${dateLabel(d)} · $n days" + (if (t != null && n > 0) " · about ${num1(kotlin.math.ceil(t / n))} ${unit.ifBlank { "" }} a day".trimEnd() else ""),
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                )
            }
            if (picking) DeadlinePicker(deadline ?: today.plus(DatePeriod(months = 1)), { deadline = it; picking = false }) { picking = false }
        }
        SectionHeader("One tap adds")
        Field(step, { step = it.filter { c -> c.isDigit() || c == '.' } }, "Step", numeric = true, suffix = unit.ifBlank { null })
        Caption(
            when {
                longTerm -> "Each tap logs this much for that day and adds it to your total. Long-press to type an exact number."
                dir == GoalDir.AT_LEAST -> "Tap the goal on Today or on the widget to add this much. Long-press to type an exact number."
                else -> "Days you stay at or under the limit count as met, even if you log nothing."
            },
            modifier = Modifier.padding(start = 4.dp, top = 8.dp),
        )
        Spacer(Modifier.height(24.dp))
        val t = target.toDoubleOrNull()
        val s = step.toDoubleOrNull()
        PrimaryButton("Save goal", enabled = name.isNotBlank() && t != null && t > 0 && s != null && s > 0) {
            app.update {
                it.upsertGoal(
                    CustomGoal(
                        id = existing?.id ?: newId(),
                        name = name.trim(),
                        icon = icon.trim(),
                        unit = unit.trim(),
                        target = t!!,
                        dir = if (longTerm) GoalDir.AT_LEAST else dir,
                        step = s!!,
                        period = period,
                        deadline = if (longTerm) deadline?.key else null,
                        createdOn = existing?.createdOn ?: today.key,
                    ),
                )
            }
            app.pop()
        }
        if (existing != null) {
            Spacer(Modifier.height(10.dp))
            GhostButton("Delete goal and its history", color = M.c.bad) {
                app.pop()
                app.undoable("Goal deleted") { it.deleteGoal(existing.id) }
            }
        }
    }
}

private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
private fun dateLabel(d: LocalDate) = "${d.day} ${MONTHS[d.month.ordinal]} ${d.year}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeadlinePicker(initial: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initial.toEpochDays() * 86_400_000L)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton({ state.selectedDateMillis?.let { onPick(LocalDate.fromEpochDays(it / 86_400_000L)) } ?: onDismiss() }) {
                Text("Set", color = M.c.accent)
            }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = M.c.dim) } },
    ) { DatePicker(state) }
}
