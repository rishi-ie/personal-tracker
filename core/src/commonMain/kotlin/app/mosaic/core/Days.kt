package app.mosaic.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlin.math.max
import kotlin.math.min

/** What the History graph and detail screens can colour by. */
sealed interface Metric {
    data object Overall : Metric
    data object Habits : Metric
    data object Water : Metric
    data object Food : Metric
    data object Sleep : Metric
    data object Weight : Metric
    data object Activity : Metric
    data class OneHabit(val id: String) : Metric
    data class Goal(val id: String) : Metric
}

enum class GoalKind { WATER, CALORIES, PROTEIN, SLEEP, WEIGHT, ACTIVITY, CUSTOM }

/** One row of "how am I doing against my goals" — shared by Today, History and the widgets. */
data class GoalProgress(
    val key: String,
    val kind: GoalKind,
    val name: String,
    val icon: String,
    val value: Double,
    val target: Double,
    val unit: String,
    val dir: GoalDir,
    /** 0..1, how far along the bar is. For AT_MOST goals this is how much of the allowance is used. */
    val progress: Double,
    val met: Boolean,
    val logged: Boolean,
    val custom: CustomGoal? = null,
    /** Long-term goals: value is the running total; these describe the rest. */
    val longTerm: Boolean = false,
    val todayValue: Double = 0.0,
    val daysLeft: Int? = null,
) {
    val over: Boolean get() = dir == GoalDir.AT_MOST && value > target

    fun valueText(): String = fmt(value)
    fun targetText(): String = fmt(target)

    private fun fmt(v: Double): String = when (kind) {
        GoalKind.WATER -> litresText(v)
        GoalKind.SLEEP -> formatDuration(v.toInt())
        GoalKind.WEIGHT, GoalKind.PROTEIN, GoalKind.CUSTOM -> num1(v)
        GoalKind.CALORIES, GoalKind.ACTIVITY -> v.toInt().toString()
    }

    /** e.g. "1.5 / 3 L", "1h 20m / 7h 30m", "2 / 4 cups". */
    fun summary(): String = if (longTerm) "${valueText()} / ${targetText()}${if (unit.isNotEmpty()) " $unit" else ""} total" else when (kind) {
        GoalKind.SLEEP -> if (logged) "${valueText()} / ${targetText()}" else "— / ${targetText()}"
        GoalKind.WEIGHT -> if (logged) "${valueText()} → ${targetText()} kg" else "Goal ${targetText()} kg"
        else -> "${valueText()} / ${targetText()}${if (unit.isNotEmpty()) " $unit" else ""}"
    }

    /** Short status line: "1.5 L to go", "Done", "200 kcal left", "50 over". */
    fun status(): String = when {
        longTerm -> when {
            met -> "Completed"
            daysLeft == null -> "${fmt(target - value)}${unitSuffix()} to go"
            daysLeft < 0 -> "${fmt(target - value)}${unitSuffix()} short · deadline passed"
            daysLeft == 0 -> "${fmt(target - value)}${unitSuffix()} to go · due today"
            else -> "${fmt(target - value)} to go · ~${fmt(kotlin.math.ceil((target - value) / (daysLeft + 1)))}/day · ${daysLeft}d left"
        }
        kind == GoalKind.WEIGHT -> if (!logged) "No weigh-in" else if (met) "Reached" else "${num1(kotlin.math.abs(value - target))} kg to go"
        kind == GoalKind.SLEEP && !logged -> "Not logged"
        dir == GoalDir.AT_MOST -> if (value > target) "${fmt(value - target)}${unitSuffix()} over" else "${fmt(target - value)}${unitSuffix()} left"
        met -> "Done"
        else -> "${fmt(target - value)}${unitSuffix()} to go"
    }

    private fun unitSuffix() = when (kind) {
        GoalKind.WATER -> " L"
        GoalKind.SLEEP -> ""
        else -> if (unit.isNotEmpty()) " $unit" else ""
    }
}

fun num1(v: Double): String {
    val r = kotlin.math.round(v * 10) / 10.0
    return if (r % 1.0 == 0.0) r.toLong().toString() else r.toString()
}

fun litresText(ml: Double): String = num1(ml / 1000.0)

data class HabitProgress(val habit: Habit, val value: Double, val completion: Double, val weekDone: Int)

data class CheckState(val check: Check, val answer: Boolean?, val manual: Boolean) {
    val good: Boolean? get() = answer?.let { it == check.desiredYes }
}


data class DaySummary(
    val date: LocalDate,
    val waterMl: Int,
    val kcal: Int,
    val proteinG: Double,
    val weightKg: Double?,
    val sleep: SleepEntry?,
    val activityMin: Int,
    val habits: List<HabitProgress>,
    val checks: List<CheckState>,
    val parts: Map<Component, Double>,
    /** null when nothing at all was logged that day. */
    val score: Double?,
    val rest: Boolean,
)

/**
 * Pre-groups every log by date once per data change so the History graph can
 * score hundreds of days without rescanning every list.
 */
class Days(val data: AppData, val today: LocalDate = Now.today()) {
    private val water = data.water.groupBy { it.date }
    private val food = data.food.groupBy { it.date }
    private val weight = data.weight.associateBy { it.date }
    private val sleep = data.sleep.associateBy { it.wakeDate }
    private val activity = data.activities.groupBy { it.date }
    private val factors = data.drinkTypes.associate { it.id to it.factor }
    private val cache = HashMap<LocalDate, DaySummary>()

    val firstDay: LocalDate = data.firstDay?.toDate() ?: today

    fun waterMl(date: LocalDate): Int =
        water[date.key].orEmpty().sumOf { it.ml * (factors[it.drinkId] ?: 1.0) }.toInt()

    fun waterEntries(date: LocalDate) = water[date.key].orEmpty().sortedBy { it.minute }
    fun foodEntries(date: LocalDate) = food[date.key].orEmpty().sortedBy { it.minute }
    fun activityEntries(date: LocalDate) = activity[date.key].orEmpty().sortedBy { it.minute }
    fun weight(date: LocalDate) = weight[date.key]?.kg
    fun sleep(date: LocalDate) = sleep[date.key]

    fun isScheduled(h: Habit, date: LocalDate): Boolean = when (h.schedule.kind) {
        ScheduleKind.DAILY, ScheduleKind.TIMES_PER_WEEK -> true
        ScheduleKind.WEEKDAYS -> date.iso in h.schedule.weekdays
    }

    fun visibleHabits(date: LocalDate): List<Habit> = data.habits.filter {
        !it.archived && it.createdOn <= date.key && isScheduled(it, date)
    }

    fun completion(h: Habit, value: Double): Double = when (h.kind) {
        HabitKind.BOOL -> if (value >= 1) 1.0 else 0.0
        else -> if (h.target <= 0) (if (value > 0) 1.0 else 0.0) else min(value / h.target, 1.0)
    }

    fun weekDone(h: Habit, date: LocalDate): Int {
        val start = date.weekStart(data.prefs.weekStartsMonday)
        return (0..6).count { completion(h, data.habitValue(h.id, start.plusDays(it))) >= 1.0 }
    }

    fun checkAnswer(c: Check, date: LocalDate): Pair<Boolean?, Boolean> {
        data.checkAnswers[date.key]?.get(c.id)?.let { return it to true }
        val src = c.auto ?: return null to false
        val ok = when (src) {
            AutoSource.WATER_GOAL -> waterMl(date) >= data.goals.waterMl
            AutoSource.WEIGHED_IN -> weight(date) != null
            AutoSource.PROTEIN_GOAL -> food[date.key].orEmpty().sumOf { it.proteinG } >= data.goals.proteinG
            AutoSource.SLEEP_GOAL -> (sleep(date)?.durationMin ?: 0) >= data.goals.sleepMin
            AutoSource.CALORIES_UNDER -> food[date.key].orEmpty().let { it.isNotEmpty() && it.sumOf { f -> f.kcal } <= data.goals.kcal }
        }
        // An unmet auto check is only "no" once the day is over.
        return (if (ok) true else if (date < today) false else null) to false
    }

    fun day(date: LocalDate): DaySummary = cache.getOrPut(date) { compute(date) }

    private fun compute(date: LocalDate): DaySummary {
        val k = date.key
        val g = data.goals
        val waterMl = waterMl(date)
        val foods = food[k].orEmpty()
        val kcal = foods.sumOf { it.kcal }
        val protein = foods.sumOf { it.proteinG }
        val weightKg = weight(date)
        val sl = sleep(date)
        val actMin = activity[k].orEmpty().sumOf { it.minutes }

        val habits = data.habits.filter { !it.archived && it.createdOn <= k && isScheduled(it, date) }.map {
            val v = data.habitValue(it.id, date)
            HabitProgress(it, v, completion(it, v), if (it.schedule.kind == ScheduleKind.TIMES_PER_WEEK) weekDone(it, date) else 0)
        }
        val checks = data.checks.filter { !it.archived }.map {
            val (a, manual) = checkAnswer(it, date)
            CheckState(it, a, manual)
        }

        val parts = LinkedHashMap<Component, Double>()
        // x-per-week habits only count on days they were done, so rest days don't drag the score.
        val scored = habits.filter { it.habit.schedule.kind != ScheduleKind.TIMES_PER_WEEK || it.value > 0 }
        if (scored.isNotEmpty()) parts[Component.HABITS] = scored.map { it.completion }.average()
        if (checks.isNotEmpty()) parts[Component.CHECKS] = checks.count { it.good == true }.toDouble() / checks.size
        parts[Component.WATER] = min(waterMl.toDouble() / max(g.waterMl, 1), 1.0)
        parts[Component.SLEEP] = min((sl?.durationMin ?: 0).toDouble() / max(g.sleepMin, 1), 1.0)
        parts[Component.FOOD] = if (foods.isEmpty()) 0.0 else {
            val p = min(protein / max(g.proteinG, 1.0), 1.0)
            val c = if (kcal <= g.kcal) 1.0 else max(0.0, 1.0 - (kcal - g.kcal).toDouble() / max(g.kcal, 1))
            (p + c) / 2
        }
        parts[Component.WEIGHT] = if (weightKg != null) 1.0 else 0.0
        if (g.activityMin > 0) parts[Component.ACTIVITY] = min(actMin.toDouble() / g.activityMin, 1.0)
        val custom = activeGoals(date)
        if (custom.isNotEmpty()) parts[Component.GOALS] = custom.map { goalPart(it, data.goalValue(it.id, date)) }.average()

        val hasData = waterMl > 0 || foods.isNotEmpty() || weightKg != null || sl != null || actMin > 0 ||
            data.habitLogs[k].orEmpty().isNotEmpty() || data.checkAnswers[k].orEmpty().isNotEmpty() ||
            data.goalLogs[k].orEmpty().isNotEmpty()

        val w = data.score.weights
        var sum = 0.0
        var wsum = 0.0
        parts.forEach { (c, v) -> val wt = w[c] ?: 1.0; sum += v * wt; wsum += wt }
        val score = if (!hasData || wsum == 0.0) null else sum / wsum

        return DaySummary(date, waterMl, kcal, protein, weightKg, sl, actMin, habits, checks, parts, score, k in data.restDays)
    }

    /** Custom goals that apply on [date]. Only daily ones feed the day score. */
    fun activeGoals(date: LocalDate, daily: Boolean = true): List<CustomGoal> =
        data.customGoals.filter { !it.archived && it.createdOn <= date.key && (!daily || it.period == GoalPeriod.DAILY) }

    /** Running total of a long-term goal up to and including [date]. */
    fun goalTotal(id: String, date: LocalDate = today): Double =
        data.goalLogs.entries.sumOf { (k, v) -> if (k <= date.key) v[id] ?: 0.0 else 0.0 }

    fun goalPart(g: CustomGoal, v: Double): Double = when (g.dir) {
        GoalDir.AT_LEAST -> if (g.target <= 0) (if (v > 0) 1.0 else 0.0) else min(v / g.target, 1.0)
        GoalDir.AT_MOST -> if (v <= g.target) 1.0 else max(0.0, 1.0 - (v - g.target) / max(g.target, 1.0))
    }

    private val startWeight: Double? = data.weight.minByOrNull { it.date }?.kg

    /** Every goal that is switched on, built-in first, then custom ones in the user's order. */
    fun goals(date: LocalDate): List<GoalProgress> {
        val d = day(date)
        val g = data.goals
        fun least(key: String, kind: GoalKind, name: String, icon: String, v: Double, t: Double, unit: String, logged: Boolean = v > 0) =
            GoalProgress(key, kind, name, icon, v, t, unit, GoalDir.AT_LEAST, if (t <= 0) 0.0 else min(v / t, 1.0), t > 0 && v >= t, logged)
        return buildList {
            add(least("water", GoalKind.WATER, "Water", "💧", d.waterMl.toDouble(), g.waterMl.toDouble(), "L"))
            add(least("protein", GoalKind.PROTEIN, "Protein", "🥩", d.proteinG, g.proteinG, "g"))
            add(GoalProgress("kcal", GoalKind.CALORIES, "Calories", "🔥", d.kcal.toDouble(), g.kcal.toDouble(), "kcal", GoalDir.AT_MOST,
                if (g.kcal <= 0) 0.0 else min(d.kcal.toDouble() / g.kcal, 1.0), d.kcal in 1..g.kcal, d.kcal > 0))
            add(least("sleep", GoalKind.SLEEP, "Sleep", "🌙", (d.sleep?.durationMin ?: 0).toDouble(), g.sleepMin.toDouble(), "", d.sleep != null))
            if (g.activityMin > 0) add(least("activity", GoalKind.ACTIVITY, "Activity", "⚡", d.activityMin.toDouble(), g.activityMin.toDouble(), "min"))
            g.weightKg?.let { goal ->
                val latest = latestWeight(date)?.kg
                val start = startWeight
                val p = when {
                    latest == null || start == null -> 0.0
                    kotlin.math.abs(start - goal) < 0.05 -> if (kotlin.math.abs(latest - goal) < 0.25) 1.0 else 0.0
                    else -> ((start - latest) / (start - goal)).coerceIn(0.0, 1.0)
                }
                add(GoalProgress("weight", GoalKind.WEIGHT, "Weight", "⚖️", latest ?: 0.0, goal, "kg", GoalDir.AT_LEAST, p, p >= 1.0, latest != null))
            }
            activeGoals(date, daily = false).forEach { cg ->
                if (cg.period == GoalPeriod.LONG_TERM) {
                    val total = goalTotal(cg.id, date)
                    val left = cg.deadline?.let { date.daysUntil(it.toDate()) }
                    val p = if (cg.target <= 0) 0.0 else min(total / cg.target, 1.0)
                    add(GoalProgress("goal:${cg.id}", GoalKind.CUSTOM, cg.name, cg.icon, total, cg.target, cg.unit, GoalDir.AT_LEAST,
                        p, total >= cg.target, total > 0, cg, longTerm = true, todayValue = data.goalValue(cg.id, date), daysLeft = left))
                    return@forEach
                }
                val v = data.goalValue(cg.id, date)
                val p = if (cg.target <= 0) 0.0 else min(v / cg.target, 1.0)
                val met = if (cg.dir == GoalDir.AT_LEAST) v >= cg.target else v <= cg.target
                add(GoalProgress("goal:${cg.id}", GoalKind.CUSTOM, cg.name, cg.icon, v, cg.target, cg.unit, cg.dir, p, met, v > 0, cg))
            }
        }
    }

    /** 0..1 value for a heatmap cell, or null for "no data". */
    fun value(metric: Metric, date: LocalDate): Double? {
        if (date > today) return null
        val d = day(date)
        return when (metric) {
            Metric.Overall -> d.score
            Metric.Habits -> if (d.habits.none { it.value > 0 }) null else d.parts[Component.HABITS]
            Metric.Water -> if (d.waterMl == 0) null else d.parts[Component.WATER]
            Metric.Food -> if (food[date.key].isNullOrEmpty()) null else d.parts[Component.FOOD]
            Metric.Sleep -> if (d.sleep == null) null else d.parts[Component.SLEEP]
            Metric.Weight -> if (d.weightKg == null) null else 1.0
            Metric.Activity -> if (d.activityMin == 0) null else
                if (data.goals.activityMin > 0) d.parts[Component.ACTIVITY] else 1.0
            is Metric.OneHabit -> {
                val h = data.habits.firstOrNull { it.id == metric.id } ?: return null
                val v = data.habitValue(h.id, date)
                if (v <= 0) null else completion(h, v)
            }
            is Metric.Goal -> {
                val g = data.customGoals.firstOrNull { it.id == metric.id } ?: return null
                if (g.createdOn > date.key) return null
                val v = data.goalValue(g.id, date)
                if (g.period == GoalPeriod.LONG_TERM) return if (v > 0) 1.0 else null
                // A limit you never logged against was kept; an untouched target is just empty.
                if (v <= 0 && g.dir == GoalDir.AT_LEAST) null else goalPart(g, v)
            }
        }
    }

    fun isGood(date: LocalDate): Boolean =
        date.key in data.restDays || (day(date).score ?: 0.0) >= data.score.goodDay

    data class Streak(val current: Int, val longest: Int, val goodDays: Int)

    fun overallStreak(): Streak = streak { isGood(it) }

    fun metricStreak(metric: Metric): Streak {
        if (metric is Metric.OneHabit) return habitStreak(metric.id)
        if (metric == Metric.Overall) return overallStreak()
        return streak { (value(metric, it) ?: 0.0) >= 1.0 }
    }

    private fun streak(good: (LocalDate) -> Boolean): Streak {
        var longest = 0
        var run = 0
        var total = 0
        for (d in daysBetween(firstDay, today)) {
            if (good(d)) { run++; total++; longest = max(longest, run) } else if (d != today) run = 0
        }
        // Today still counts as in progress: an unfinished today doesn't break the streak.
        return Streak(run, longest, total)
    }

    fun habitStreak(id: String): Streak {
        val h = data.habits.firstOrNull { it.id == id } ?: return Streak(0, 0, 0)
        val start = maxOf(firstDay, h.createdOn.toDate())
        if (h.schedule.kind == ScheduleKind.TIMES_PER_WEEK) {
            var run = 0; var longest = 0; var total = 0
            var w = start.weekStart(data.prefs.weekStartsMonday)
            val thisWeek = today.weekStart(data.prefs.weekStartsMonday)
            while (w <= thisWeek) {
                val n = weekDone(h, w)
                total += n
                if (n >= h.schedule.timesPerWeek) { run++; longest = max(longest, run) } else if (w != thisWeek) run = 0
                w = w.plusDays(7)
            }
            return Streak(run, longest, total)
        }
        var run = 0; var longest = 0; var total = 0
        for (d in daysBetween(start, today)) {
            if (!isScheduled(h, d)) continue
            val ok = completion(h, data.habitValue(id, d)) >= 1.0
            if (ok) { run++; total++; longest = max(longest, run) } else if (d != today) run = 0
        }
        return Streak(run, longest, total)
    }

    /** Daily numbers for charts, oldest first. */
    fun series(metric: Metric, days: Int): List<Pair<LocalDate, Double?>> =
        (days - 1 downTo 0).map { today.minusDays(it) }.map { d ->
            d to when (metric) {
                Metric.Water -> waterMl(d).toDouble().takeIf { it > 0 }
                Metric.Food -> food[d.key]?.sumOf { it.kcal }?.toDouble()
                Metric.Sleep -> sleep(d)?.durationMin?.toDouble()
                Metric.Weight -> weight(d)
                Metric.Activity -> activity[d.key]?.sumOf { it.minutes }?.toDouble()
                is Metric.Goal -> data.goalLogs[d.key]?.get(metric.id)
                else -> value(metric, d)
            }
        }

    /** Trailing moving average over the last [window] logged values within [window] days. */
    fun weightAverage(date: LocalDate, window: Int = 7): Double? {
        val vals = (0 until window).mapNotNull { weight(date.minusDays(it)) }
        return if (vals.isEmpty()) null else vals.average()
    }

    fun latestWeight(onOrBefore: LocalDate = today): WeightEntry? =
        data.weight.filter { it.date <= onOrBefore.key }.maxByOrNull { it.date }

    fun latestSleep(): SleepEntry? = data.sleep.maxByOrNull { it.wakeDate }
}

fun level(v: Double?): Int = when {
    v == null || v <= 0.0 -> 0
    v < 0.25 -> 1
    v < 0.5 -> 2
    v < 1.0 -> 3
    else -> 4
}
