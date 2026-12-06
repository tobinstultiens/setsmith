package io.github.tobinstultiens.setsmith.core.domain.export

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.time.LocalDate

/** Every one of the ten exercise types fills exactly the cells it records and leaves the others empty. */
@RunWith(Parameterized::class)
class WorkoutLayoutTest(
    private val type: ExerciseType,
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun types(): List<ExerciseType> = ExerciseType.entries
    }

    private val date = LocalDate.of(2026, 12, 2)
    private val exercise = Exercise(id = 1, name = "Any", categoryId = 1, type = type)

    // Every value is stored non-zero, so a value the type does not record would show up if it leaked.
    private val set =
        WorkoutSet(
            exerciseId = 1,
            date = date,
            weightKg = 82.5,
            reps = 8,
            distanceMetres = 5000.0,
            distanceUnit = DistanceUnit.KILOMETRES,
            durationSeconds = 3725,
            comment = "felt good",
        )

    @Test
    fun `filled cells follow the type`() {
        val row = WorkoutLayout.row(set, exercise, "Cat", UnitSystem.METRIC)
        val expected =
            listOf(
                "2026-12-02",
                "Any",
                "Cat",
                if (type.hasWeight) "82.5" else "",
                if (type.hasWeight) "kg" else "",
                if (type.hasReps) "8" else "",
                if (type.hasDistance) "5" else "",
                if (type.hasDistance) "km" else "",
                if (type.hasTime) "1:02:05" else "",
                "Normal",
                "felt good",
                "",
                "",
            )
        assertEquals(expected, row)
        assertEquals(WorkoutLayout.header.size, row.size)
    }

    @Test
    fun `a recorded zero is written as zero, not left empty`() {
        val zero = set.copy(weightKg = 0.0, reps = 0, distanceMetres = 0.0, durationSeconds = 0)
        val row = WorkoutLayout.row(zero, exercise, "Cat", UnitSystem.METRIC)
        assertEquals(if (type.hasWeight) "0" else "", row[3])
        assertEquals(if (type.hasReps) "0" else "", row[5])
        assertEquals(if (type.hasDistance) "0" else "", row[6])
        assertEquals(if (type.hasTime) "0:00:00" else "", row[8])
    }

    @Test
    fun `a value the type does not record stays empty although zero is stored`() {
        val stored = WorkoutSet(exerciseId = 1, date = date)
        val row = WorkoutLayout.row(stored, exercise, "Cat", UnitSystem.METRIC)
        assertEquals(if (type.hasWeight) "0" else "", row[3])
        assertEquals(if (type.hasWeight) "kg" else "", row[4])
        assertEquals(if (type.hasDistance) "m" else "", row[7])
    }

    @Test
    fun `weights are written in the exercise's own unit, resolved against the app's`() {
        val inPounds = exercise.copy(weightUnit = ExerciseWeightUnit.POUNDS)
        val inKilograms = exercise.copy(weightUnit = ExerciseWeightUnit.KILOGRAMS)

        val poundsInMetricApp = WorkoutLayout.row(set, inPounds, "Cat", UnitSystem.METRIC)
        val kilogramsInImperialApp = WorkoutLayout.row(set, inKilograms, "Cat", UnitSystem.IMPERIAL)
        val defaultInImperialApp = WorkoutLayout.row(set, exercise, "Cat", UnitSystem.IMPERIAL)

        // 82.5 kg is 181.88 lb, as the training screen shows it.
        assertEquals(if (type.hasWeight) listOf("181.88", "lb") else listOf("", ""), poundsInMetricApp.subList(3, 5))
        assertEquals(if (type.hasWeight) listOf("82.5", "kg") else listOf("", ""), kilogramsInImperialApp.subList(3, 5))
        assertEquals(if (type.hasWeight) listOf("181.88", "lb") else listOf("", ""), defaultInImperialApp.subList(3, 5))
        // Distances keep the unit they were entered in whatever the weight unit.
        assertEquals(if (type.hasDistance) listOf("5", "km") else listOf("", ""), poundsInMetricApp.subList(6, 8))
    }
}
