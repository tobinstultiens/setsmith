package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The tick list of a day (GAP-01): the exercises and sets in the day's order, and each way to tick and untick. */
class WorkoutTicksTest {
    private val day = LocalDate.of(2026, 12, 2)

    // Stored out of order: exercise 2 is first in the day, then 1; exercise 1's set 11 comes after set 10.
    private val sets =
        listOf(
            WorkoutSet(id = 11, exerciseId = 1, date = day, order = 2, exercisePosition = 1),
            WorkoutSet(id = 10, exerciseId = 1, date = day, order = 1, exercisePosition = 1),
            WorkoutSet(id = 20, exerciseId = 2, date = day, order = 1, exercisePosition = 0),
            WorkoutSet(id = 12, exerciseId = 1, date = day, order = 3, exercisePosition = 1),
        )

    private fun ticks(vararg unticked: Long) = WorkoutTicks.of(sets, unticked.toSet())

    @Test
    fun `everything is ticked at first, in the day's order`() {
        val ticks = ticks()

        assertEquals(listOf(2L, 1L), ticks.groups.map { it.exerciseId })
        assertEquals(listOf(10L, 11L, 12L), ticks.groups[1].setIds)
        assertEquals(listOf(20L, 10L, 11L, 12L), ticks.tickedIds)
        assertTrue(ticks.hasTicked)
        assertTrue(ticks.isAllTicked(1))
        assertFalse(ticks.isNoneTicked(1))
    }

    @Test
    fun `a set is unticked and ticked again`() {
        val unticked = ticks().withSet(11, ticked = false)

        assertEquals(listOf(20L, 10L, 12L), unticked.tickedIds)
        assertFalse(unticked.isTicked(11))
        assertFalse(unticked.isAllTicked(1))
        assertFalse(unticked.isNoneTicked(1))
        assertEquals(ticks(), unticked.withSet(11, ticked = true))
    }

    @Test
    fun `tick all and untick all of one exercise leave the others alone`() {
        val none = ticks().withExercise(1, ticked = false)

        assertEquals(listOf(20L), none.tickedIds)
        assertTrue(none.isNoneTicked(1))
        assertTrue(none.isAllTicked(2))

        val partly = ticks(11, 20).withExercise(1, ticked = true)
        assertEquals(listOf(10L, 11L, 12L), partly.tickedIds)
        assertTrue(partly.isAllTicked(1))
        assertTrue(partly.isNoneTicked(2))
    }

    @Test
    fun `toggling an exercise unticks it when all is ticked and ticks it otherwise`() {
        assertTrue(ticks().toggleExercise(1).isNoneTicked(1))
        assertTrue(ticks(10).toggleExercise(1).isAllTicked(1))
        assertTrue(ticks(10, 11, 12).toggleExercise(1).isAllTicked(1))
    }

    @Test
    fun `nothing ticked is not anything ticked`() {
        val none = ticks().withAll(ticked = false)

        assertFalse(none.hasTicked)
        assertEquals(emptyList<Long>(), none.tickedIds)
        assertTrue(none.withSet(12, ticked = true).hasTicked)
        assertTrue(none.withAll(ticked = true).hasTicked)
        assertEquals(ticks(), none.withAll(ticked = true))
    }

    @Test
    fun `an unticked set that is no longer on the day is ignored and a new set starts ticked`() {
        val ticks = ticks(99, 10)

        assertEquals(listOf(20L, 11L, 12L), ticks.tickedIds)
        val added =
            WorkoutTicks.of(
                sets + WorkoutSet(id = 30, exerciseId = 3, date = day, exercisePosition = 2),
                setOf(99, 10),
            )
        assertEquals(listOf(20L, 11L, 12L, 30L), added.tickedIds)
        assertFalse(ticks.isAllTicked(7))
        assertTrue(ticks.isNoneTicked(7))
        assertEquals(ticks, ticks.withExercise(7, ticked = false).copy(unticked = ticks.unticked))
    }

    @Test
    fun `the ticked sets of a list come back in the day's order`() {
        val ticked = ticks(11).tickedSets(sets)

        assertEquals(listOf(20L, 10L, 12L), ticked.map { it.id })
    }
}
