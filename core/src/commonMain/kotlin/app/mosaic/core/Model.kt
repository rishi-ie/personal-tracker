package app.mosaic.core

import kotlinx.serialization.Serializable

// All dates are ISO strings ("2026-12-08") and times are minutes since midnight.
// That keeps the JSON readable and the store trivially portable to other platforms.

@Serializable
enum class HabitKind { BOOL, COUNT, TIMED }

@Serializable
enum class ScheduleKind { DAILY, WEEKDAYS, TIMES_PER_WEEK }

/** weekdays use ISO numbers: 1 = Monday … 7 = Sunday. */
@Serializable
data class Schedule(
    val kind: ScheduleKind = ScheduleKind.DAILY,
    val weekdays: Set<Int> = emptySet(),
    val timesPerWeek: Int = 3,
)

@Serializable
data class Habit(
    val id: String,
    val name: String,
    val icon: String = "",
    val kind: HabitKind = HabitKind.BOOL,
    /** Count for COUNT, minutes for TIMED, ignored for BOOL. */
    val target: Double = 1.0,
    val unit: String = "",
    val schedule: Schedule = Schedule(),
    val reminderMinute: Int? = null,
    val archived: Boolean = false,
    val createdOn: String,
)

@Serializable
enum class AutoSource { WATER_GOAL, WEIGHED_IN, PROTEIN_GOAL, SLEEP_GOAL, CALORIES_UNDER }

@Serializable
data class Check(
    val id: String,
    val question: String,
    val desiredYes: Boolean = true,
    val auto: AutoSource? = null,
    val archived: Boolean = false,
)

@Serializable
data class DrinkType(val id: String, val name: String, val factor: Double = 1.0, val archived: Boolean = false)

@Serializable
data class Container(val id: String, val ml: Int, val label: String = "")

@Serializable
data class ActivityType(val id: String, val name: String, val archived: Boolean = false)

@Serializable
enum class Meal { BREAKFAST, LUNCH, DINNER, SNACK }

@Serializable
data class WaterEntry(val id: String, val date: String, val minute: Int, val drinkId: String, val ml: Int)

@Serializable
data class FoodEntry(
    val id: String,
    val date: String,
    val minute: Int,
    val meal: Meal,
    val name: String,
    val kcal: Int,
    val proteinG: Double,
)

@Serializable
data class SavedFood(val name: String, val kcal: Int, val proteinG: Double, val uses: Int = 1, val lastUsed: Long = 0)

@Serializable
data class WeightEntry(val date: String, val kg: Double)

@Serializable
data class SleepEntry(val wakeDate: String, val bedMinute: Int, val wakeMinute: Int, val quality: Int = 3) {
    val durationMin: Int get() = ((wakeMinute - bedMinute) % 1440 + 1440) % 1440
}

@Serializable
data class ActivityEntry(
    val id: String,
    val date: String,
    val minute: Int,
    val typeId: String,
    val minutes: Int,
    val note: String = "",
)

@Serializable
data class Goals(
    val waterMl: Int = 3000,
    val kcal: Int = 2200,
    val proteinG: Double = 120.0,
    val sleepMin: Int = 450,
    val weightKg: Double? = null,
    val activityMin: Int = 0,
)

@Serializable
enum class GoalDir { AT_LEAST, AT_MOST }

/** DAILY resets every day; LONG_TERM adds up every day's logs toward one total. */
@Serializable
enum class GoalPeriod { DAILY, LONG_TERM }

/** A daily target the user defines themselves, e.g. "Steps ≥ 10000" or "Coffee ≤ 2 cups". */
@Serializable
data class CustomGoal(
    val id: String,
    val name: String,
    val icon: String = "",
    val unit: String = "",
    val target: Double = 1.0,
    val dir: GoalDir = GoalDir.AT_LEAST,
    /** How much one tap on Today or the widget adds. */
    val step: Double = 1.0,
    val period: GoalPeriod = GoalPeriod.DAILY,
    /** LONG_TERM only: optional "by" date. */
    val deadline: String? = null,
    val archived: Boolean = false,
    val createdOn: String,
)

@Serializable
enum class Component { HABITS, CHECKS, WATER, SLEEP, FOOD, WEIGHT, ACTIVITY, GOALS }

@Serializable
data class ScorePrefs(
    val weights: Map<Component, Double> = Component.entries.associateWith { 1.0 },
    /** A day at or above this score keeps the overall streak alive. */
    val goodDay: Double = 0.5,
    val restDaysPerWeek: Int = 1,
)

@Serializable
enum class ThemeMode { SYSTEM, DARK, LIGHT }

@Serializable
enum class Section { GOALS, HABITS, CHECKS, HEALTH }

@Serializable
data class Reminders(
    val waterOn: Boolean = true,
    val waterEveryMin: Int = 90,
    val waterStart: Int = 9 * 60,
    val waterEnd: Int = 22 * 60,
    val waterSmart: Boolean = true,
    val morningOn: Boolean = true,
    val morningMinute: Int = 8 * 60,
    val eveningOn: Boolean = true,
    val eveningMinute: Int = 21 * 60 + 30,
    val habitsOn: Boolean = true,
)

@Serializable
data class Prefs(
    val theme: ThemeMode = ThemeMode.DARK,
    val accent: Long = 0xFFFF6A3D,
    val reduceMotion: Boolean = false,
    val haptics: Boolean = true,
    val weekStartsMonday: Boolean = true,
    /** Two container ids used for one-tap water buttons (Today card, widget, notification). */
    val quickContainers: List<String> = listOf("c250", "c500"),
    val sections: List<Section> = Section.entries,
    val hiddenSections: Set<Section> = emptySet(),
)

@Serializable
data class AppData(
    val version: Int = CURRENT_VERSION,
    val onboarded: Boolean = false,
    val firstDay: String? = null,
    val goals: Goals = Goals(),
    val prefs: Prefs = Prefs(),
    val score: ScorePrefs = ScorePrefs(),
    val reminders: Reminders = Reminders(),
    val drinkTypes: List<DrinkType> = emptyList(),
    val containers: List<Container> = emptyList(),
    val activityTypes: List<ActivityType> = emptyList(),
    val habits: List<Habit> = emptyList(),
    val checks: List<Check> = emptyList(),
    val savedFoods: List<SavedFood> = emptyList(),
    val water: List<WaterEntry> = emptyList(),
    val food: List<FoodEntry> = emptyList(),
    val weight: List<WeightEntry> = emptyList(),
    val sleep: List<SleepEntry> = emptyList(),
    val activities: List<ActivityEntry> = emptyList(),
    /** date -> habitId -> value (1/0 for BOOL, count, or minutes). */
    val habitLogs: Map<String, Map<String, Double>> = emptyMap(),
    /** habitId -> epoch millis a running timer started at. */
    val timers: Map<String, Long> = emptyMap(),
    /** date -> checkId -> answer. Absent = unanswered (or auto). */
    val checkAnswers: Map<String, Map<String, Boolean>> = emptyMap(),
    val restDays: Set<String> = emptySet(),
    val customGoals: List<CustomGoal> = emptyList(),
    /** date -> goalId -> value logged that day. */
    val goalLogs: Map<String, Map<String, Double>> = emptyMap(),
)

const val CURRENT_VERSION = 3
