package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection.DOWN
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection.UP
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem.IMPERIAL
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem.METRIC
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class MeasurementGoalProgressTest {
    private val start = LocalDateTime.of(2026, 11, 1, 7, 30)
    private val weight = MeasurementUnit.SYSTEM_WEIGHT

    /** Entries of one measurement, one a day from [start], with ids 1, 2, 3, ... in the order given. */
    private fun daily(vararg values: Double): List<MeasurementEntry> =
        values.mapIndexed { index, value ->
            MeasurementEntry(index + 1L, 1, start.plusDays(index.toLong()), value)
        }

    private fun arrow(
        goal: MeasurementGoal,
        entries: List<MeasurementEntry>,
        system: UnitSystem = METRIC,
    ) = MeasurementGoalProgress.arrow(goal, GoalEntries.of(entries), weight, system)

    /** The remaining difference to [goal]; [start] is the goal's start value (null: none, the first entry counts). */
    private fun remaining(
        goal: Double,
        entries: List<MeasurementEntry>,
        system: UnitSystem = METRIC,
        start: Double? = null,
    ) = MeasurementGoalProgress.remaining(
        MeasurementGoal.SpecificValue(goal, start),
        GoalEntries.of(entries),
        weight,
        system,
    )

    @Test
    fun `goal entries are the first, the one before the latest and the latest, by date and time then id`() {
        val sameTime = start.plusDays(3)
        val entries =
            listOf(
                MeasurementEntry(5, 1, sameTime, 80.0),
                MeasurementEntry(2, 1, start, 82.0),
                MeasurementEntry(9, 1, sameTime, 79.5),
                MeasurementEntry(1, 1, start, 82.5),
                MeasurementEntry(3, 1, start.plusDays(1), 81.0),
            )
        val goalEntries = GoalEntries.of(entries)
        assertEquals(1L, goalEntries.first?.id)
        assertEquals(5L, goalEntries.previous?.id)
        assertEquals(9L, goalEntries.latest?.id)

        val single = GoalEntries.of(daily(80.0))
        assertEquals(single.first, single.latest)
        assertNull(single.previous)
        assertEquals(GoalEntries(null, null, null), GoalEntries.of(emptyList()))
    }

    @Test
    fun `an increase goal shows a green arrow up and a red arrow down`() {
        assertEquals(GoalArrow(UP, towardsGoal = true), arrow(MeasurementGoal.Increase, daily(80.0, 79.0, 80.5)))
        assertEquals(GoalArrow(DOWN, towardsGoal = false), arrow(MeasurementGoal.Increase, daily(80.0, 81.0, 80.9)))
    }

    @Test
    fun `a decrease goal shows a green arrow down and a red arrow up`() {
        assertEquals(GoalArrow(DOWN, towardsGoal = true), arrow(MeasurementGoal.Decrease, daily(82.0, 81.2)))
        assertEquals(GoalArrow(UP, towardsGoal = false), arrow(MeasurementGoal.Decrease, daily(82.0, 81.2, 81.3)))
    }

    @Test
    fun `equal values, a single entry or no entry show no arrow`() {
        for (goal in listOf(MeasurementGoal.Increase, MeasurementGoal.Decrease)) {
            assertNull(arrow(goal, daily(80.0, 81.0, 81.0)))
            assertNull(arrow(goal, daily(80.0)))
            assertNull(arrow(goal, emptyList()))
        }
    }

    @Test
    fun `values equal as shown are equal`() {
        // 82.4 kg and 82.40027 kg (181.66 lb typed back) both show as 82.40 kg and 181.66 lb.
        assertNull(arrow(MeasurementGoal.Increase, daily(82.4, 82.40027)))
        assertNull(arrow(MeasurementGoal.Increase, daily(82.4, 82.40027), IMPERIAL))
        // 0.004 kg apart is not visible in kilograms but is in pounds (0.01 lb).
        assertNull(arrow(MeasurementGoal.Increase, daily(80.0, 80.004)))
        assertEquals(GoalArrow(UP, true), arrow(MeasurementGoal.Increase, daily(80.0, 80.004), IMPERIAL))
    }

    @Test
    fun `no goal and a specific value show no arrow`() {
        assertNull(arrow(MeasurementGoal.None, daily(80.0, 81.0)))
        assertNull(arrow(MeasurementGoal.SpecificValue(85.0), daily(80.0, 81.0)))
    }

    @Test
    fun `the remaining difference goes up from below and down from above`() {
        assertEquals(GoalRemaining.ToGo(2.3, UP), remaining(80.0, daily(76.0, 77.7)))
        assertEquals(GoalRemaining.ToGo(2.3, DOWN), remaining(75.0, daily(79.0, 77.3)))
    }

    @Test
    fun `the remaining difference is worked out as shown`() {
        // 82.4 kg is 181.66 lb, 80 kg is 176.37 lb: 5.29 lb to go, not 5.2911....
        assertEquals(GoalRemaining.ToGo(5.29, DOWN), remaining(80.0, daily(83.0, 82.4), IMPERIAL))
        assertEquals(GoalRemaining.ToGo(2.4, DOWN), remaining(80.0, daily(83.0, 82.4)))
    }

    @Test
    fun `from below the goal is reached at the goal and above it`() {
        assertEquals(GoalRemaining.Reached, remaining(80.0, daily(76.0, 80.0)))
        assertEquals(GoalRemaining.Reached, remaining(80.0, daily(76.0, 81.5)))
        // 79.996 kg shows as 80.00 kg: reached as shown.
        assertEquals(GoalRemaining.Reached, remaining(80.0, daily(76.0, 79.996)))
        assertEquals(GoalRemaining.ToGo(0.01, UP), remaining(80.0, daily(76.0, 79.99)))
    }

    @Test
    fun `from above the goal is reached at the goal and below it`() {
        assertEquals(GoalRemaining.Reached, remaining(75.0, daily(80.0, 75.0)))
        assertEquals(GoalRemaining.Reached, remaining(75.0, daily(80.0, 74.0)))
        assertEquals(GoalRemaining.ToGo(0.5, DOWN), remaining(75.0, daily(80.0, 75.5)))
    }

    @Test
    fun `a goal passed and come back is to go again, from the side it started on`() {
        // Started below 80, went past it, came back below.
        assertEquals(GoalRemaining.ToGo(1.0, UP), remaining(80.0, daily(76.0, 81.0, 79.0)))
        // Started above 75, went below it, came back above.
        assertEquals(GoalRemaining.ToGo(1.5, DOWN), remaining(75.0, daily(80.0, 74.0, 76.5)))
        // The same with a start value below the goal and an older first entry above it.
        assertEquals(GoalRemaining.ToGo(1.0, UP), remaining(80.0, daily(85.0, 76.0, 81.0, 79.0), start = 76.0))
    }

    @Test
    fun `the start value, not the first entry ever, decides the side`() {
        // 85 kg years ago, 75 kg when the goal of 80 kg was set to build back up: 5 kg to go up, not reached.
        val history = daily(85.0, 82.0, 75.0)
        assertEquals(GoalRemaining.ToGo(5.0, UP), remaining(80.0, history, start = 75.0))
        assertEquals(GoalRemaining.ToGo(2.0, UP), remaining(80.0, daily(85.0, 82.0, 75.0, 78.0), start = 75.0))
        assertEquals(GoalRemaining.Reached, remaining(80.0, daily(85.0, 82.0, 75.0, 80.5), start = 75.0))
        // The same entries judged from the first one (no start value) would have called it reached.
        assertEquals(GoalRemaining.Reached, remaining(80.0, history))
    }

    @Test
    fun `a start at the goal is reached only while the latest value is at the goal`() {
        assertEquals(GoalRemaining.Reached, remaining(80.0, daily(80.0), start = 80.0))
        assertEquals(GoalRemaining.ToGo(2.0, DOWN), remaining(80.0, daily(80.0, 82.0), start = 80.0))
        assertEquals(GoalRemaining.ToGo(2.0, UP), remaining(80.0, daily(80.0, 78.0), start = 80.0))
        assertEquals(GoalRemaining.Reached, remaining(80.0, daily(80.0, 82.0, 80.0), start = 80.0))
        // Equal as shown: 80.004 kg is 80.00 kg.
        assertEquals(GoalRemaining.Reached, remaining(80.0, daily(80.004), start = 80.004))
    }

    @Test
    fun `without a start value the first entry, logged after the goal was set, decides the side`() {
        assertEquals(GoalRemaining.ToGo(1.0, UP), remaining(80.0, daily(76.0, 79.0)))
        assertEquals(GoalRemaining.Reached, remaining(80.0, daily(76.0, 80.0)))
        assertEquals(GoalRemaining.ToGo(1.0, DOWN), remaining(75.0, daily(80.0, 76.0)))
        assertEquals(GoalRemaining.Reached, remaining(75.0, daily(80.0, 75.0)))
        // A first entry at the goal is a start at the goal.
        assertEquals(GoalRemaining.Reached, remaining(80.0, daily(80.0)))
        assertEquals(GoalRemaining.ToGo(2.0, DOWN), remaining(80.0, daily(80.0, 82.0)))
    }

    @Test
    fun `saving the goal again after crossing it takes the new side`() {
        val entries = daily(76.0, 81.0, 83.0)
        // Saved at 76 kg: 80 kg was approached from below and is reached.
        assertEquals(GoalRemaining.Reached, remaining(80.0, entries, start = 76.0))
        // Saved again at 83 kg: now approached from above, 3 kg to go down.
        assertEquals(GoalRemaining.ToGo(3.0, DOWN), remaining(80.0, entries, start = 83.0))
    }

    @Test
    fun `a start value without entries shows nothing`() {
        assertNull(remaining(80.0, emptyList(), start = 75.0))
    }

    @Test
    fun `a single entry is both the first and the latest`() {
        assertEquals(GoalRemaining.ToGo(4.0, UP), remaining(80.0, daily(76.0)))
        assertEquals(GoalRemaining.ToGo(5.0, DOWN), remaining(75.0, daily(80.0)))
    }

    @Test
    fun `without entries or without a specific value there is no remaining difference`() {
        assertNull(remaining(80.0, emptyList()))
        for (goal in listOf(MeasurementGoal.None, MeasurementGoal.Increase, MeasurementGoal.Decrease)) {
            assertNull(MeasurementGoalProgress.remaining(goal, GoalEntries.of(daily(70.0, 75.0)), weight, METRIC))
        }
    }

    @Test
    fun `a goal set in pounds is reached in pounds and in kilograms alike`() {
        val goal = MeasurementConversion.toStored(165.0, weight, IMPERIAL)
        val entries = daily(80.0, MeasurementConversion.toStored(165.0, weight, IMPERIAL))
        assertEquals(GoalRemaining.Reached, remaining(goal, entries, IMPERIAL))
        assertEquals(GoalRemaining.Reached, remaining(goal, entries, METRIC))
        // 77.111 kg shows as 170.00 lb: 5 lb to go down to 165 lb.
        assertEquals(GoalRemaining.ToGo(5.0, DOWN), remaining(goal, daily(80.0, 77.111), IMPERIAL))
    }
}
