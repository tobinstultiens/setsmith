package io.github.tobinstultiens.setsmith.shared

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.time.LocalDate
import java.util.Locale

/** The row text of a set of each of the ten exercise types. */
@RunWith(Parameterized::class)
class SetFormatterAllTypesTest(
    private val type: ExerciseType,
    private val expected: String,
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases(): List<Array<Any>> =
            listOf(
                arrayOf(ExerciseType.WEIGHT_AND_REPS, "80 kg × 8"),
                arrayOf(ExerciseType.DISTANCE_AND_TIME, "5 km · 25:00"),
                arrayOf(ExerciseType.WEIGHT_AND_DISTANCE, "80 kg × 5 km"),
                arrayOf(ExerciseType.WEIGHT_AND_TIME, "80 kg × 25:00"),
                arrayOf(ExerciseType.REPS_AND_DISTANCE, "8 × 5 km"),
                arrayOf(ExerciseType.REPS_AND_TIME, "8 × 25:00"),
                arrayOf(ExerciseType.WEIGHT, "80 kg"),
                arrayOf(ExerciseType.REPS, "8 reps"),
                arrayOf(ExerciseType.DISTANCE, "5 km"),
                arrayOf(ExerciseType.TIME, "25:00"),
            )
    }

    private val formatter =
        SetFormatter(UnitSystem.METRIC, Locale.US, UnitLabels("kg", "lb", "m", "km", "mi", "ft", "reps"))

    private fun set(
        distanceMetres: Double = 5000.0,
        seconds: Long = 1500,
        unit: DistanceUnit = DistanceUnit.KILOMETRES,
    ) = WorkoutSet(
        exerciseId = 1,
        date = LocalDate.of(2026, 12, 2),
        weightKg = 80.0,
        reps = 8,
        distanceMetres = distanceMetres,
        distanceUnit = unit,
        durationSeconds = seconds,
    )

    @Test
    fun `a set is shown with the fields of its type in the order weight, reps, distance, time`() {
        assertEquals(expected, formatter.format(set(), type))
    }

    @Test
    fun `a distance typed in miles is shown in miles as typed`() {
        val miles = set(distanceMetres = 8046.72, unit = DistanceUnit.MILES)
        val text = formatter.format(miles, type)
        assertEquals(expected.replace("5 km", "5 mi"), text)
    }

    @Test
    fun `an hour or more shows hours`() {
        val text = formatter.format(set(seconds = 3723), type)
        assertEquals(expected.replace("25:00", "1:02:03"), text)
    }
}
