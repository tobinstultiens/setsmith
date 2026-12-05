package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEffect.AWAY
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEffect.NEUTRAL
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEffect.TOWARDS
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

/** The change of the latest entry that a row of the body tracker's list shows: which way, how far, and towards the goal or not. */
class MeasurementLatestChangeTest {
    private val start = LocalDateTime.of(2026, 11, 1, 7, 30)
    private val weight = MeasurementUnit.SYSTEM_WEIGHT

    private fun latestChange(
        goal: MeasurementGoal,
        vararg values: Double,
        system: UnitSystem = METRIC,
    ): EntryChange? {
        val entries =
            values.mapIndexed { index, value ->
                MeasurementEntry(index + 1L, 1, start.plusDays(index.toLong()), value)
            }
        return MeasurementChanges.latest(GoalEntries.of(entries), goal, weight, system)
    }

    @Test
    fun `without an earlier entry there is no change`() {
        assertNull(latestChange(MeasurementGoal.Decrease))
        assertNull(latestChange(MeasurementGoal.Decrease, 80.0))
    }

    @Test
    fun `an increase goal makes a rise towards and a fall away`() {
        assertEquals(EntryChange(UP, 1.0, TOWARDS), latestChange(MeasurementGoal.Increase, 80.0, 81.0))
        assertEquals(EntryChange(DOWN, 1.0, AWAY), latestChange(MeasurementGoal.Increase, 80.0, 79.0))
    }

    @Test
    fun `a decrease goal makes a fall towards and a rise away`() {
        assertEquals(EntryChange(DOWN, 0.5, TOWARDS), latestChange(MeasurementGoal.Decrease, 80.0, 79.5))
        assertEquals(EntryChange(UP, 0.5, AWAY), latestChange(MeasurementGoal.Decrease, 80.0, 80.5))
    }

    @Test
    fun `a specific value above and below is judged by the distance to it`() {
        val goal = MeasurementGoal.SpecificValue(75.0)
        assertEquals(TOWARDS, latestChange(goal, 80.0, 79.0)!!.effect)
        assertEquals(AWAY, latestChange(goal, 80.0, 81.0)!!.effect)
        assertEquals(TOWARDS, latestChange(goal, 70.0, 72.0)!!.effect)
        assertEquals(AWAY, latestChange(goal, 70.0, 69.0)!!.effect)
    }

    @Test
    fun `no goal is neutral`() {
        assertEquals(EntryChange(UP, 1.0, NEUTRAL), latestChange(MeasurementGoal.None, 80.0, 81.0))
    }

    @Test
    fun `equal values are no change and neutral against any goal`() {
        assertEquals(EntryChange(null, 0.0, NEUTRAL), latestChange(MeasurementGoal.Increase, 80.0, 80.0))
        assertEquals(EntryChange(null, 0.0, NEUTRAL), latestChange(MeasurementGoal.SpecificValue(70.0), 80.0, 80.0))
    }

    @Test
    fun `the latest two entries count, in time order and not in the order they were added`() {
        val entries =
            listOf(
                MeasurementEntry(1, 1, start.plusDays(2), 79.0),
                MeasurementEntry(2, 1, start, 85.0),
                MeasurementEntry(3, 1, start.plusDays(1), 80.0),
            )
        assertEquals(
            EntryChange(DOWN, 1.0, TOWARDS),
            MeasurementChanges.latest(GoalEntries.of(entries), MeasurementGoal.Decrease, weight, METRIC),
        )
    }

    @Test
    fun `pounds are compared as shown`() {
        // 80 kg is 176.37 lb and 80.1 kg is 176.59 lb.
        val change = latestChange(MeasurementGoal.Increase, 80.0, 80.1, system = IMPERIAL)!!
        assertEquals(UP, change.direction)
        assertEquals(0.22, change.amount, 1e-9)
    }
}
