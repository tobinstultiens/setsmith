package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedExercise
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PredefinedSetRulesTest {
    private val day = LocalDate.of(2026, 11, 30)
    private val lifting = ExerciseType.WEIGHT_AND_REPS

    private fun logged(
        id: Long,
        order: Int,
        weightKg: Double = 0.0,
        reps: Int = 0,
        date: LocalDate = day.minusDays(7),
        exerciseId: Long = 1,
        distanceMetres: Double = 0.0,
        distanceUnit: DistanceUnit = DistanceUnit.METRES,
        durationSeconds: Long = 0,
    ) = WorkoutSet(
        id = id,
        exerciseId = exerciseId,
        date = date,
        order = order,
        weightKg = weightKg,
        reps = reps,
        distanceMetres = distanceMetres,
        distanceUnit = distanceUnit,
        durationSeconds = durationSeconds,
    )

    private fun planned(
        weightKg: Double? = null,
        reps: Int? = null,
    ) = PredefinedSetValues(weightKg = weightKg, reps = reps)

    // Resolving blank fields (the cases RTN-02 names, and the ones around them).

    @Test
    fun `a fixed value is kept, whatever the last workout did`() {
        val resolved = PredefinedSetRules.resolve(listOf(planned(100.0, 5)), listOf(logged(1, 1, 80.0, 8)), lifting)

        assertEquals(listOf(planned(100.0, 5)), resolved)
    }

    @Test
    fun `a blank field takes the value of the set at the same position of the last workout`() {
        val last = listOf(logged(1, 1, 80.0, 8), logged(2, 2, 85.0, 6), logged(3, 3, 90.0, 4))

        val resolved = PredefinedSetRules.resolve(listOf(planned(), planned(), planned()), last, lifting)

        assertEquals(listOf(planned(80.0, 8), planned(85.0, 6), planned(90.0, 4)), resolved)
    }

    @Test
    fun `without history a blank field stays empty`() {
        val resolved = PredefinedSetRules.resolve(listOf(planned(), planned(reps = 5)), emptyList(), lifting)

        assertEquals(listOf(planned(), planned(reps = 5)), resolved)
    }

    @Test
    fun `with fewer past sets than planned sets the extra planned sets keep their blanks`() {
        val last = listOf(logged(1, 1, 80.0, 8), logged(2, 2, 85.0, 6))

        val resolved =
            PredefinedSetRules.resolve(listOf(planned(), planned(), planned(), planned(reps = 3)), last, lifting)

        assertEquals(listOf(planned(80.0, 8), planned(85.0, 6), planned(), planned(reps = 3)), resolved)
    }

    @Test
    fun `fixed and blank fields mix within one set`() {
        val last = listOf(logged(1, 1, 80.0, 8), logged(2, 2, 85.0, 6))

        val resolved = PredefinedSetRules.resolve(listOf(planned(weightKg = 100.0), planned(reps = 10)), last, lifting)

        assertEquals(listOf(planned(100.0, 8), planned(85.0, 10)), resolved)
    }

    @Test
    fun `positions follow the stored set order of the day, not the ids`() {
        // Reordered on the Track tab: set 3 is now the first set of that day.
        val last = listOf(logged(1, 2, 80.0, 8), logged(3, 1, 70.0, 10))

        val resolved = PredefinedSetRules.resolve(listOf(planned(), planned()), last, lifting)

        assertEquals(listOf(planned(70.0, 10), planned(80.0, 8)), resolved)
    }

    @Test
    fun `a past value of zero is no value, so the field stays empty`() {
        // A bodyweight set: the weight field was left empty, stored as zero.
        val resolved = PredefinedSetRules.resolve(listOf(planned()), listOf(logged(1, 1, 0.0, 12)), lifting)

        assertEquals(listOf(planned(reps = 12)), resolved)
    }

    @Test
    fun `a blank distance comes with the unit it was entered in and a fixed one keeps its own`() {
        val type = ExerciseType.DISTANCE_AND_TIME
        val last =
            listOf(
                logged(1, 1, distanceMetres = 5000.0, distanceUnit = DistanceUnit.KILOMETRES, durationSeconds = 1500),
                logged(2, 2, distanceMetres = 1609.344, distanceUnit = DistanceUnit.MILES, durationSeconds = 480),
            )
        val fixedMile = PredefinedSetValues(distanceMetres = 1609.344, distanceUnit = DistanceUnit.MILES)

        val resolved = PredefinedSetRules.resolve(listOf(PredefinedSetValues.Blank, fixedMile), last, type)

        assertEquals(
            listOf(
                PredefinedSetValues(
                    distanceMetres = 5000.0,
                    distanceUnit = DistanceUnit.KILOMETRES,
                    durationSeconds = 1500,
                ),
                fixedMile.copy(durationSeconds = 480),
            ),
            resolved,
        )
    }

    @Test
    fun `only the fields of the exercise's type are resolved`() {
        // A set from before a type change still has its old values; a time exercise takes only the time.
        val resolved =
            PredefinedSetRules.resolve(
                listOf(PredefinedSetValues.Blank),
                listOf(logged(1, 1, weightKg = 20.0, reps = 5, durationSeconds = 60)),
                ExerciseType.TIME,
            )

        assertEquals(listOf(PredefinedSetValues(durationSeconds = 60)), resolved)
    }

    // Which workout is "the last one".

    @Test
    fun `the last workout is the latest day before the logged day, and a workout after it is ignored`() {
        val history =
            listOf(
                logged(1, 1, 60.0, 8, date = day.minusDays(14)),
                logged(2, 1, 70.0, 6, date = day.minusDays(7)),
                logged(3, 2, 72.5, 5, date = day.minusDays(7)),
                // The day being logged and a later day do not count.
                logged(4, 1, 75.0, 5, date = day),
                logged(5, 1, 100.0, 1, date = day.plusDays(3)),
            )

        assertEquals(listOf(2L, 3L), PredefinedSetRules.previousWorkout(history, day).map { it.id })
        assertEquals(listOf(1L), PredefinedSetRules.previousWorkout(history, day.minusDays(7)).map { it.id })
        assertEquals(emptyList<WorkoutSet>(), PredefinedSetRules.previousWorkout(history, day.minusDays(14)))
    }

    // The fields of a type.

    @Test
    fun `a stored set never has a field its type does not record`() {
        val full =
            PredefinedSetValues(
                weightKg = 20.0,
                reps = 5,
                distanceMetres = 100.0,
                distanceUnit = DistanceUnit.FEET,
                durationSeconds = 30,
            )

        assertEquals(PredefinedSetValues(weightKg = 20.0, reps = 5), PredefinedSetRules.forType(full, lifting))
        assertEquals(
            PredefinedSetValues(reps = 5, distanceMetres = 100.0, distanceUnit = DistanceUnit.FEET),
            PredefinedSetRules.forType(full, ExerciseType.REPS_AND_DISTANCE),
        )
        assertEquals(PredefinedSetValues(durationSeconds = 30), PredefinedSetRules.forType(full, ExerciseType.TIME))
        assertTrue(PredefinedSetValues.Blank.isBlank)
        assertFalse(PredefinedSetValues(reps = 0).isBlank)
    }

    @Test
    fun `a type change clears the fields the new type does not have and keeps the rest, for every pair of types`() {
        val full =
            PredefinedSetValues(
                weightKg = 20.0,
                reps = 5,
                distanceMetres = 100.0,
                distanceUnit = DistanceUnit.FEET,
                durationSeconds = 30,
            )
        for (from in ExerciseType.entries) {
            for (to in ExerciseType.entries) {
                val before = PredefinedSetRules.forType(full, from)
                val after = PredefinedSetRules.afterTypeChange(before, from, to)
                val removed = TypeChangeRules.removedFields(from, to)
                // The same fields as on logged sets go; nothing else changes, and fields the new type adds are blank.
                assertEquals("$from -> $to", PredefinedSetRules.forType(before, to), after)
                assertEquals(
                    "$from -> $to",
                    SetField.WEIGHT in removed,
                    before.weightKg != null && after.weightKg == null,
                )
                assertEquals("$from -> $to", after.distanceMetres == null, after.distanceUnit == null)
            }
        }
        // A set left with nothing is kept as an all-blank set.
        assertEquals(
            PredefinedSetValues.Blank,
            PredefinedSetRules.afterTypeChange(
                PredefinedSetValues(weightKg = 50.0),
                ExerciseType.WEIGHT,
                ExerciseType.TIME,
            ),
        )
    }

    @Test
    fun `keeping the numbers on a unit change rewrites a fixed weight and leaves a blank one blank`() {
        val kept =
            PredefinedSetRules.withKeptNumbers(
                PredefinedSetValues(weightKg = 100.0, reps = 5),
                UnitSystem.METRIC,
                UnitSystem.IMPERIAL,
            )

        assertEquals(100.0, UnitConverter.toDisplayWeight(kept.weightKg!!, UnitSystem.IMPERIAL), 0.0)
        assertEquals(5, kept.reps)
        assertEquals(
            PredefinedSetValues(reps = 5),
            PredefinedSetRules.withKeptNumbers(PredefinedSetValues(reps = 5), UnitSystem.METRIC, UnitSystem.IMPERIAL),
        )
    }

    // Add from workout.

    @Test
    fun `a logged day becomes the exercises in workout order, each with its sets as fixed values in set order`() {
        val sets =
            listOf(
                logged(11, 2, 82.5, 5, date = day, exerciseId = 7),
                logged(12, 1, 80.0, 5, date = day, exerciseId = 7),
                logged(13, 1, 0.0, 12, date = day, exerciseId = 4),
                logged(14, 1, date = day, exerciseId = 9, durationSeconds = 90),
                logged(15, 1, 50.0, 5, date = day, exerciseId = 99),
            )
        val types = mapOf(7L to lifting, 4L to lifting, 9L to ExerciseType.TIME)

        val planned = PredefinedSetRules.fromWorkout(sets, types::get)

        assertEquals(
            listOf(
                PlannedExercise(7, listOf(planned(80.0, 5), planned(82.5, 5))),
                // A logged zero is what was done: it is planned as a fixed zero.
                PlannedExercise(4, listOf(planned(0.0, 12))),
                PlannedExercise(9, listOf(PredefinedSetValues(durationSeconds = 90))),
            ),
            planned,
        )
    }

    @Test
    fun `a logged distance is planned with the unit it was entered in`() {
        val set = logged(1, 1, reps = 10, distanceMetres = 30.48, distanceUnit = DistanceUnit.FEET)

        assertEquals(
            PredefinedSetValues(reps = 10, distanceMetres = 30.48, distanceUnit = DistanceUnit.FEET),
            PredefinedSetRules.fromLoggedSet(set, ExerciseType.REPS_AND_DISTANCE),
        )
    }
}
