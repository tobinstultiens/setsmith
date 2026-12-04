package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection.DOWN
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class EntryContextRulesTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val now = LocalDateTime.of(2026, 12, 2, 7, 30)
    private val entries =
        listOf(
            MeasurementEntry(1, 1, now.minusDays(10), 82.0),
            MeasurementEntry(2, 1, now.minusDays(3), 81.0),
            MeasurementEntry(3, 1, now.plusDays(1), 79.0),
        )

    private fun context(
        dateTime: LocalDateTime,
        editedId: Long,
        typed: Double,
        system: UnitSystem = UnitSystem.METRIC,
    ) = EntryContextRules.of(
        entries,
        dateTime,
        editedId,
        typed,
        today,
        MeasurementShown(MeasurementGoal.Decrease, MeasurementUnit.SYSTEM_WEIGHT, system),
    )

    @Test
    fun `a new entry compares with the latest entry before it`() {
        val context = context(now, editedId = 0, typed = 80.0)!!

        assertEquals(81.0, context.lastValue, 0.0)
        assertEquals(EntryAge.Days(3), context.age)
        assertEquals(EntryChange(DOWN, 1.0, GoalEffect.TOWARDS), context.change)
    }

    @Test
    fun `an edited entry compares with the entry before it, not with itself or a later one`() {
        val context = context(now.minusDays(3), editedId = 2, typed = 81.5)!!

        assertEquals(82.0, context.lastValue, 0.0)
        assertEquals(EntryAge.Days(10), context.age)
        assertEquals(EntryChange(DOWN, 0.5, GoalEffect.TOWARDS), context.change)
    }

    @Test
    fun `the first entry has no earlier one so there is no context`() {
        assertNull(context(now.minusDays(10), editedId = 1, typed = 82.0))
        assertNull(context(now.minusDays(30), editedId = 0, typed = 82.0))
    }

    @Test
    fun `an entry at the same time counts as earlier only when it was added before`() {
        val sameTime = listOf(MeasurementEntry(7, 1, now, 80.0), MeasurementEntry(8, 1, now, 81.0))

        assertEquals(8L, EntryContextRules.lastBefore(sameTime, now, editedId = 0)!!.id)
        assertEquals(7L, EntryContextRules.lastBefore(sameTime, now, editedId = 8)!!.id)
        assertNull(EntryContextRules.lastBefore(sameTime, now, editedId = 7))
    }

    @Test
    fun `there is no difference while the typed value is not valid, but the last entry is still shown`() {
        val context = context(now, editedId = 0, typed = 0.0)!!

        assertEquals(81.0, context.lastValue, 0.0)
        assertNull(context.change)
    }

    @Test
    fun `pounds show the last value and the difference in pounds`() {
        val context = context(now, editedId = 0, typed = 178.0, system = UnitSystem.IMPERIAL)!!

        // 81 kg is 178.57 lb.
        assertEquals(178.57, context.lastValue, 1e-9)
        assertEquals(EntryChange(DOWN, 0.57, GoalEffect.TOWARDS), context.change)
    }
}
