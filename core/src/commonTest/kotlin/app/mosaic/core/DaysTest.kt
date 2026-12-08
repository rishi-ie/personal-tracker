package app.mosaic.core

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DaysTest {
    private val today = LocalDate(2026, 12, 8)
    private val base = Seed.initial().copy(firstDay = today.minusDays(3).key, checks = emptyList())

    @Test fun emptyDayHasNoScore() {
        assertNull(Days(base, today).day(today).score)
    }

    @Test fun waterUsesHydrationFactor() {
        val d = base.addWater(today, 1000, "coffee").addWater(today, 500)
        assertEquals(1300, Days(d, today).waterMl(today))
    }

    @Test fun sleepCrossesMidnight() {
        assertEquals(450, SleepEntry(today.key, 23 * 60 + 30, 7 * 60).durationMin)
    }

    @Test fun habitTapCountsUp() {
        val h = Habit("h", "Push", kind = HabitKind.COUNT, target = 3.0, createdOn = today.minusDays(3).key)
        var d = base.upsertHabit(h)
        repeat(3) { d = d.tapHabit("h", today) }
        assertEquals(1.0, Days(d, today).day(today).habits.single().completion)
    }

    @Test fun streakIgnoresUnfinishedToday() {
        val h = Habit("h", "Read", createdOn = today.minusDays(3).key)
        var d = base.upsertHabit(h)
        for (i in 1..3) d = d.tapHabit("h", today.minusDays(i))
        assertEquals(3, Days(d, today).habitStreak("h").current)
    }

    @Test fun jsonRoundTrip() {
        val d = base.addWater(today, 250).setWeight(today, 72.4)
        val text = MosaicStore.json.encodeToString(AppData.serializer(), d)
        assertEquals(d, MosaicStore.json.decodeFromString(AppData.serializer(), text))
        assertTrue(text.contains("72.4"))
    }

    @Test fun customGoalStepsAndScores() {
        val g = CustomGoal("steps", "Steps", unit = "steps", target = 10000.0, step = 2500.0, createdOn = today.minusDays(3).key)
        var d = base.upsertGoal(g)
        repeat(4) { d = d.stepGoal("steps", today) }
        val days = Days(d, today)
        val gp = days.goals(today).single { it.custom != null }
        assertTrue(gp.met)
        assertEquals(1.0, days.day(today).parts[Component.GOALS])
        assertEquals("Done", gp.status())
    }

    @Test fun limitGoalGoesOver() {
        val g = CustomGoal("coffee", "Coffee", unit = "cups", target = 2.0, dir = GoalDir.AT_MOST, createdOn = today.minusDays(3).key)
        val d = base.upsertGoal(g).setGoalValue("coffee", today, 3.0)
        val gp = Days(d, today).goals(today).single { it.custom != null }
        assertTrue(gp.over)
        assertEquals("1 cups over", gp.status())
        // An untouched limit counts as kept on the heatmap.
        assertEquals(1.0, Days(d, today).value(Metric.Goal("coffee"), today.minusDays(1)))
    }

    @Test fun optionalBuiltInGoalsAppearWhenSet() {
        val days = Days(base.copy(goals = base.goals.copy(activityMin = 30, weightKg = 70.0)), today)
        val keys = days.goals(today).map { it.key }
        assertTrue("activity" in keys && "weight" in keys)
        assertEquals(4, Days(base, today).goals(today).size)
    }

    @Test fun migrationMovesOldAccentAndAddsGoalsSection() {
        val old = base.copy(version = 1, prefs = base.prefs.copy(accent = 0xFFC8F560, sections = listOf(Section.HABITS, Section.HEALTH)))
        val m = old.migrate()
        assertEquals(0xFFFF6A3D, m.prefs.accent)
        assertEquals(Section.GOALS, m.prefs.sections.first())
        assertEquals(Section.entries.toSet(), m.prefs.sections.toSet())
    }

    @Test fun deletingGoalDropsItsLogs() {
        val g = CustomGoal("p", "Pages", createdOn = today.key)
        val d = base.upsertGoal(g).stepGoal("p", today).deleteGoal("p")
        assertTrue(d.goalLogs.isEmpty())
    }

    @Test fun longTermGoalAddsUpAcrossDays() {
        val g = CustomGoal("pu", "Push-ups", unit = "reps", target = 1000.0, step = 50.0,
            period = GoalPeriod.LONG_TERM, deadline = today.plusDays(9).key, createdOn = today.minusDays(3).key)
        var d = base.upsertGoal(g)
        for (i in 0..3) d = d.stepGoal("pu", today.minusDays(i), times = 2)
        val days = Days(d, today)
        val gp = days.goals(today).single { it.custom != null }
        assertEquals(400.0, gp.value)
        assertEquals(9, gp.daysLeft)
        assertTrue(gp.longTerm && !gp.met)
        // Long-term goals don't pull the day score around.
        assertNull(days.day(today).parts[Component.GOALS])
        assertEquals("600 to go · ~60/day · 9d left", gp.status())
    }

    @Test fun oldFilesWithChecklistStillLoad() {
        val old = """{"version":2,"prefs":{"sections":["GOALS","HABITS","CHECKLIST","HEALTH"],"hiddenSections":["CHECKLIST"]},
            "score":{"weights":{"HABITS":1.0,"CHECKLIST":2.0}},"checklist":[{"id":"x","title":"t","recurring":false,"createdOn":"2026-12-01"}]}"""
        val d = MosaicStore.decode(old)
        assertTrue(Section.entries.toSet() == d.prefs.sections.toSet())
        assertEquals(setOf(Component.HABITS), d.score.weights.keys)
    }
}
