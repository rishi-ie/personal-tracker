package app.mosaic.core

import kotlinx.datetime.LocalDate

// Pure state transitions. The app, widgets and notification actions all go through these,
// so a tap on a widget and a tap in the app behave identically.

fun AppData.rollover(today: LocalDate): AppData =
    if (firstDay == null) copy(firstDay = today.key) else this

// ---- water ----
fun AppData.addWater(date: LocalDate, ml: Int, drinkId: String = "water", minute: Int = defaultMinute(date)) =
    copy(water = water + WaterEntry(newId(), date.key, minute, drinkId, ml))

fun AppData.addWaterContainer(date: LocalDate, containerId: String): AppData {
    val c = containers.firstOrNull { it.id == containerId } ?: return this
    return addWater(date, c.ml)
}

fun AppData.upsertWater(e: WaterEntry) = copy(water = water.filterNot { it.id == e.id } + e)
fun AppData.deleteWater(id: String) = copy(water = water.filterNot { it.id == id })

// ---- food ----
fun AppData.upsertFood(e: FoodEntry): AppData {
    val existing = savedFoods.firstOrNull { it.name.equals(e.name, ignoreCase = true) }
    val saved = if (e.name.isBlank()) savedFoods else
        savedFoods.filterNot { it === existing } +
            SavedFood(e.name.trim(), e.kcal, e.proteinG, (existing?.uses ?: 0) + 1, Now.millis())
    return copy(food = food.filterNot { it.id == e.id } + e, savedFoods = saved)
}

fun AppData.deleteFood(id: String) = copy(food = food.filterNot { it.id == id })
fun AppData.deleteSavedFood(name: String) = copy(savedFoods = savedFoods.filterNot { it.name == name })

// ---- weight / sleep / activity ----
fun AppData.setWeight(date: LocalDate, kg: Double) =
    copy(weight = weight.filterNot { it.date == date.key } + WeightEntry(date.key, kg))

fun AppData.deleteWeight(date: String) = copy(weight = weight.filterNot { it.date == date })

fun AppData.setSleep(e: SleepEntry) = copy(sleep = sleep.filterNot { it.wakeDate == e.wakeDate } + e)
fun AppData.deleteSleep(date: String) = copy(sleep = sleep.filterNot { it.wakeDate == date })

fun AppData.upsertActivity(e: ActivityEntry) = copy(activities = activities.filterNot { it.id == e.id } + e)
fun AppData.deleteActivity(id: String) = copy(activities = activities.filterNot { it.id == id })

// ---- habits ----
fun AppData.habitValue(id: String, date: LocalDate): Double = habitLogs[date.key]?.get(id) ?: 0.0

fun AppData.setHabitValue(id: String, date: LocalDate, value: Double): AppData {
    val day = habitLogs[date.key].orEmpty().toMutableMap()
    if (value <= 0.0) day.remove(id) else day[id] = value
    val logs = habitLogs.toMutableMap()
    if (day.isEmpty()) logs.remove(date.key) else logs[date.key] = day
    return copy(habitLogs = logs)
}

/** The single "tap" on a habit: toggle a yes/no, +1 a count, start/stop a timer. */
fun AppData.tapHabit(id: String, date: LocalDate, nowMillis: Long = Now.millis()): AppData {
    val h = habits.firstOrNull { it.id == id } ?: return this
    val v = habitValue(id, date)
    return when (h.kind) {
        HabitKind.BOOL -> setHabitValue(id, date, if (v >= 1) 0.0 else 1.0)
        HabitKind.COUNT -> setHabitValue(id, date, v + 1)
        HabitKind.TIMED -> {
            val started = timers[id]
            if (started == null) copy(timers = timers + (id to nowMillis))
            else {
                val mins = ((nowMillis - started) / 60_000.0).coerceAtLeast(1.0)
                setHabitValue(id, date, v + kotlin.math.round(mins)).copy(timers = timers - id)
            }
        }
    }
}

fun AppData.completeHabit(id: String, date: LocalDate): AppData {
    val h = habits.firstOrNull { it.id == id } ?: return this
    return setHabitValue(id, date, if (h.kind == HabitKind.BOOL) 1.0 else maxOf(h.target, habitValue(id, date)))
}

fun AppData.upsertHabit(h: Habit): AppData {
    val idx = habits.indexOfFirst { it.id == h.id }
    return copy(habits = if (idx < 0) habits + h else habits.toMutableList().also { it[idx] = h })
}

fun AppData.deleteHabit(id: String) = copy(
    habits = habits.filterNot { it.id == id },
    habitLogs = habitLogs.mapValues { it.value - id }.filterValues { it.isNotEmpty() },
    timers = timers - id,
)

fun <T> List<T>.move(from: Int, to: Int): List<T> {
    if (from !in indices || to !in indices) return this
    return toMutableList().also { val x = it.removeAt(from); it.add(to, x) }
}

// ---- checks ----
fun AppData.setCheck(id: String, date: LocalDate, answer: Boolean?): AppData {
    val day = checkAnswers[date.key].orEmpty().toMutableMap()
    if (answer == null) day.remove(id) else day[id] = answer
    val all = checkAnswers.toMutableMap()
    if (day.isEmpty()) all.remove(date.key) else all[date.key] = day
    return copy(checkAnswers = all)
}

fun AppData.upsertCheck(c: Check): AppData {
    val idx = checks.indexOfFirst { it.id == c.id }
    return copy(checks = if (idx < 0) checks + c else checks.toMutableList().also { it[idx] = c })
}

fun AppData.deleteCheck(id: String) = copy(checks = checks.filterNot { it.id == id })

fun AppData.toggleRestDay(date: LocalDate) =
    copy(restDays = if (date.key in restDays) restDays - date.key else restDays + date.key)

fun defaultMinute(date: LocalDate): Int = if (date == Now.today()) Now.minute() else 12 * 60

// ---- migration ----
/** Brings data saved by an older build up to date. */
fun AppData.migrate(): AppData {
    var d = this
    if (d.version < 2) {
        // v1 shipped with a lime accent; v2 moved the default to Ember.
        if (d.prefs.accent == 0xFFC8F560) d = d.copy(prefs = d.prefs.copy(accent = 0xFFFF6A3D))
    }
    val missing = Section.entries.filter { it !in d.prefs.sections }
    if (missing.isNotEmpty()) d = d.copy(prefs = d.prefs.copy(sections = missing.filter { it == Section.GOALS } + d.prefs.sections + missing.filter { it != Section.GOALS }))
    return if (d.version == CURRENT_VERSION) d else d.copy(version = CURRENT_VERSION)
}

// ---- custom goals ----
fun AppData.goalValue(id: String, date: LocalDate): Double = goalLogs[date.key]?.get(id) ?: 0.0

fun AppData.setGoalValue(id: String, date: LocalDate, value: Double): AppData {
    val day = goalLogs[date.key].orEmpty()
    val next = if (value <= 0.0) day - id else day + (id to value)
    return copy(goalLogs = if (next.isEmpty()) goalLogs - date.key else goalLogs + (date.key to next))
}

fun AppData.stepGoal(id: String, date: LocalDate, times: Int = 1): AppData {
    val g = customGoals.firstOrNull { it.id == id } ?: return this
    return setGoalValue(id, date, (goalValue(id, date) + g.step * times).coerceAtLeast(0.0))
}

fun AppData.upsertGoal(g: CustomGoal): AppData {
    val i = customGoals.indexOfFirst { it.id == g.id }
    return copy(customGoals = if (i < 0) customGoals + g else customGoals.toMutableList().also { it[i] = g })
}

fun AppData.deleteGoal(id: String) = copy(
    customGoals = customGoals.filterNot { it.id == id },
    goalLogs = goalLogs.mapValues { it.value - id }.filterValues { it.isNotEmpty() },
)
