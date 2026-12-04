package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEffect.AWAY
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEffect.NEUTRAL
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEffect.TOWARDS
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection.DOWN
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection.UP
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem.IMPERIAL
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem.METRIC
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class MeasurementChangesTest {
    private val day = LocalDateTime.of(2026, 11, 1, 7, 30)
    private val weight = MeasurementUnit.SYSTEM_WEIGHT

    private fun between(
        previous: Double?,
        current: Double,
        goal: MeasurementGoal = MeasurementGoal.None,
    ) = MeasurementChanges.between(previous, current, goal, weight, METRIC)

    @Test
    fun `the first entry has no change`() {
        assertNull(between(null, 80.0))
        assertEquals(emptyMap<Long, EntryChange>(), perEntry(entry(1, day, 80.0)))
    }

    @Test
    fun `a rise and a fall are signed by direction with the distance as shown`() {
        assertEquals(EntryChange(UP, 0.5, NEUTRAL), between(80.0, 80.5))
        assertEquals(EntryChange(DOWN, 1.25, NEUTRAL), between(80.0, 78.75))
    }

    @Test
    fun `equal values are no change, also when they only differ beyond the shown precision`() {
        assertEquals(EntryChange(null, 0.0, NEUTRAL), between(80.0, 80.0, MeasurementGoal.Increase))
        assertEquals(EntryChange(null, 0.0, NEUTRAL), between(80.001, 80.004, MeasurementGoal.Decrease))
    }

    @Test
    fun `an increase goal makes a rise towards and a fall away`() {
        assertEquals(TOWARDS, between(80.0, 81.0, MeasurementGoal.Increase)!!.effect)
        assertEquals(AWAY, between(80.0, 79.0, MeasurementGoal.Increase)!!.effect)
    }

    @Test
    fun `a decrease goal makes a fall towards and a rise away`() {
        assertEquals(TOWARDS, between(80.0, 79.0, MeasurementGoal.Decrease)!!.effect)
        assertEquals(AWAY, between(80.0, 81.0, MeasurementGoal.Decrease)!!.effect)
    }

    @Test
    fun `no goal is neutral either way`() {
        assertEquals(NEUTRAL, between(80.0, 81.0)!!.effect)
        assertEquals(NEUTRAL, between(80.0, 79.0)!!.effect)
    }

    @Test
    fun `a specific value is approached from above, from below and from both sides`() {
        val goal = MeasurementGoal.SpecificValue(75.0)
        // Above the goal: falling is closer, rising further.
        assertEquals(TOWARDS, between(80.0, 79.0, goal)!!.effect)
        assertEquals(AWAY, between(80.0, 81.0, goal)!!.effect)
        // Below the goal: rising is closer, falling further.
        assertEquals(TOWARDS, between(70.0, 72.0, goal)!!.effect)
        assertEquals(AWAY, between(70.0, 69.0, goal)!!.effect)
        // Passing the goal to the other side, ending closer or further away.
        assertEquals(TOWARDS, between(80.0, 74.0, goal)!!.effect)
        assertEquals(AWAY, between(76.0, 70.0, goal)!!.effect)
        // Ending as far from it as it began, on the other side.
        assertEquals(NEUTRAL, between(78.0, 72.0, goal)!!.effect)
        // Standing on the goal and leaving it is away; reaching it is towards.
        assertEquals(AWAY, between(75.0, 76.0, goal)!!.effect)
        assertEquals(TOWARDS, between(76.0, 75.0, goal)!!.effect)
    }

    @Test
    fun `pounds are compared and measured as shown`() {
        // 80 kg is 176.37 lb and 80.1 kg is 176.59 lb.
        val change = MeasurementChanges.between(80.0, 80.1, MeasurementGoal.Increase, weight, IMPERIAL)!!
        assertEquals(UP, change.direction)
        assertEquals(0.22, change.amount, 1e-9)
        assertEquals(TOWARDS, change.effect)
    }

    @Test
    fun `a specific value in pounds is judged on the shown numbers`() {
        // The goal is 79.5 kg = 175.27 lb; 80 kg = 176.37 lb and 79 kg = 174.17 lb are both 1.1 lb away.
        val goal = MeasurementGoal.SpecificValue(79.5)
        assertEquals(NEUTRAL, MeasurementChanges.between(80.0, 79.0, goal, weight, IMPERIAL)!!.effect)
    }

    @Test
    fun `each entry compares with the one before it by date and time, several on one day and added out of order`() {
        val entries =
            arrayOf(
                entry(4, day.plusDays(1).withHour(20), 80.4),
                entry(1, day, 82.0),
                entry(3, day.plusDays(1).withHour(8), 80.9),
                // Added later than 3 and 4 but dated between ids 1 and 3.
                entry(5, day.plusHours(1), 81.0),
                // Same time as id 1, added later: after it.
                entry(6, day, 83.0),
            )

        val changes = perEntry(*entries, goal = MeasurementGoal.Decrease)

        // Time order: id 1 (82.0), id 6 (83.0), id 5 (81.0), id 3 (80.9), id 4 (80.4).
        assertEquals(setOf(6L, 5L, 3L, 4L), changes.keys)
        assertEquals(EntryChange(UP, 1.0, AWAY), changes[6])
        assertEquals(EntryChange(DOWN, 2.0, TOWARDS), changes[5])
        assertEquals(EntryChange(DOWN, 0.1, TOWARDS), changes[3])
        assertEquals(EntryChange(DOWN, 0.5, TOWARDS), changes[4])
    }

    @Test
    fun `two entries on one day compare with each other and the first of the day with the day before`() {
        val changes =
            perEntry(
                entry(1, day, 80.0),
                entry(2, day.plusDays(1).withHour(7), 79.0),
                entry(3, day.plusDays(1).withHour(21), 79.0),
            )

        assertEquals(EntryChange(DOWN, 1.0, NEUTRAL), changes[2])
        assertEquals(EntryChange(null, 0.0, NEUTRAL), changes[3])
    }

    @Test
    fun `typing compares the shown value with the last one and ignores an invalid value`() {
        val goal = MeasurementGoal.Decrease
        assertEquals(EntryChange(DOWN, 1.5, TOWARDS), MeasurementChanges.typed(80.0, 78.5, goal, weight, METRIC))
        // In pounds the typed number is pounds: 176.37 lb is the 80 kg of the last entry.
        assertEquals(EntryChange(null, 0.0, NEUTRAL), MeasurementChanges.typed(80.0, 176.37, goal, weight, IMPERIAL))
        assertNull(MeasurementChanges.typed(80.0, 0.0, goal, weight, METRIC))
        assertNull(MeasurementChanges.typed(null, 78.5, goal, weight, METRIC))
    }

    private fun entry(
        id: Long,
        dateTime: LocalDateTime,
        value: Double,
    ) = MeasurementEntry(id, 1, dateTime, value)

    private fun perEntry(
        vararg entries: MeasurementEntry,
        goal: MeasurementGoal = MeasurementGoal.None,
    ) = MeasurementChanges.perEntry(entries.toList(), goal, weight, METRIC)
}
