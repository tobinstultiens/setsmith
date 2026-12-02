package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.time.LocalDate

/** The totals of a workout over all ten exercise types. */
@RunWith(Parameterized::class)
class WorkoutTotalsTest(
    private val type: ExerciseType,
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun types(): List<ExerciseType> = ExerciseType.entries
    }

    private val sets =
        listOf(
            set(
                1,
                order = 1,
                weightKg = 80.0,
                reps = 8,
                metres = 5_000.0,
                seconds = 1_500,
                unit = DistanceUnit.KILOMETRES,
            ),
            set(2, order = 2, weightKg = 82.5, reps = 6, metres = 1_609.344, seconds = 600, unit = DistanceUnit.MILES),
        )

    @Test
    fun `only the totals of the recorded fields are present`() {
        val totals = WorkoutTotals.of(type, sets)

        assertEquals(2, totals.setCount)
        assertEquals(type.hasWeight && type.hasReps, totals.volumeKg != null)
        assertEquals(type.hasWeight && !type.hasReps, totals.weightKg != null)
        assertEquals(type.hasReps, totals.reps != null)
        assertEquals(type.hasDistance, totals.distanceMetres != null)
        assertEquals(type.hasDistance, totals.distanceUnit != null)
        assertEquals(type.hasTime, totals.durationSeconds != null)
    }

    @Test
    fun `the sums are exact`() {
        val totals = WorkoutTotals.of(type, sets)

        // 80 x 8 + 82.5 x 6 = 640 + 495
        if (type.hasWeight && type.hasReps) assertEquals(1_135.0, totals.volumeKg!!, 0.0)
        if (type.hasWeight && !type.hasReps) assertEquals(162.5, totals.weightKg!!, 0.0)
        if (type.hasReps) assertEquals(14, totals.reps)
        if (type.hasDistance) assertEquals(6_609.344, totals.distanceMetres!!, 0.0)
        if (type.hasTime) assertEquals(2_100L, totals.durationSeconds)
    }

    @Test
    fun `the distance unit is the unit of the most recent set`() {
        // The set with the higher order is the most recent, whatever the order of the list.
        val totals = WorkoutTotals.of(type, sets.reversed())

        if (type.hasDistance) assertEquals(DistanceUnit.MILES, totals.distanceUnit)
    }

    @Test
    fun `no sets give zero totals`() {
        val totals = WorkoutTotals.of(type, emptyList())

        assertEquals(0, totals.setCount)
        assertNull(totals.distanceUnit)
    }

    private fun set(
        id: Long,
        order: Int,
        weightKg: Double,
        reps: Int,
        metres: Double,
        seconds: Long,
        unit: DistanceUnit,
    ) = WorkoutSet(
        id = id,
        exerciseId = 1,
        date = LocalDate.of(2026, 12, 2),
        order = order,
        weightKg = weightKg,
        reps = reps,
        distanceMetres = metres,
        durationSeconds = seconds,
        distanceUnit = unit,
    )
}
