package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Tick lists and the shared text of a day with drops and planned sets (EFF-01). */
class ChainTicksAndSharingTest {
    private val day = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(1, "Bench", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)

    private fun set(
        id: Long,
        order: Int,
        kg: Double,
        parent: Long? = null,
        planned: Boolean = false,
    ) = WorkoutSet(
        id = id,
        exerciseId = bench.id,
        date = day,
        order = order,
        weightKg = kg,
        reps = 5,
        setType = if (parent != null) SetType.DROP else SetType.NORMAL,
        parentSetId = parent,
        isPlanned = planned,
    )

    /** 100 with drops 70 and 50, then 102.5, then a planned 105. */
    private val sets =
        listOf(
            set(1, 1, 100.0),
            set(2, 2, 70.0, parent = 1),
            set(3, 3, 50.0, parent = 1),
            set(4, 4, 102.5),
            set(5, 5, 105.0, planned = true),
        )

    @Test
    fun `a drop is ticked with its set and a chain is counted once`() {
        val ticks = WorkoutTicks.of(sets)
        // 100 with its drops and 102.5 are done; the planned 105 is ticked too but counted apart (EFF-06).
        assertEquals(2, ticks.tickedCount)
        assertEquals(1, ticks.tickedPlannedCount)
        assertTrue(ticks.hasTickedDone)
        // Unticking a drop unticks its set and every drop of it.
        val withoutChain = ticks.withSet(2, ticked = false)
        assertFalse(withoutChain.isTicked(1))
        assertFalse(withoutChain.isTicked(3))
        assertTrue(withoutChain.isTicked(4))
        assertEquals(1, withoutChain.tickedCount)
        assertEquals(1, withoutChain.tickedPlannedCount)
        assertEquals(1, withoutChain.withSet(5, ticked = false).tickedCount)
        assertEquals(0, withoutChain.withSet(5, ticked = false).tickedPlannedCount)
        // Only the planned set ticked: something is ticked, but nothing done to share.
        val plannedOnly = withoutChain.withSet(4, ticked = false)
        assertTrue(plannedOnly.hasTicked)
        assertFalse(plannedOnly.hasTickedDone)
        assertEquals(listOf(4L, 5L), withoutChain.tickedIds)
        assertEquals(ticks, withoutChain.withSet(1, ticked = true))
    }

    @Test
    fun `the shared day leaves planned sets out, numbers drops with their set and adds them to the volume`() {
        val share =
            WorkoutSharing.content(
                day,
                sets,
                listOf(bench),
                null,
                UnitSystem.METRIC,
                WorkoutShareOptions(includeVolume = true, includeSetCounts = true),
            )
        val exercise = share.exercises.single()
        assertEquals(listOf(1 to 1L, 1 to 2L, 1 to 3L, 2 to 4L), exercise.sets.map { it.number to it.set.id })
        // The drops are marked, so the text can put them under their set (EFF-03).
        assertEquals(listOf(false, true, true, false), exercise.sets.map { it.isDrop })
        assertEquals(2, exercise.setCount)
        assertEquals(2, share.totals?.setCount)
        // 100 x 5 + 70 x 5 + 50 x 5 + 102.5 x 5 = 1612.5; the planned 105 is not in it.
        assertEquals(1612.5, exercise.volume!!.amount, 0.0)
    }
}
