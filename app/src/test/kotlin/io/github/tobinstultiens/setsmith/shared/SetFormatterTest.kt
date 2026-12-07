package io.github.tobinstultiens.setsmith.shared

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class SetFormatterTest {
    private val labels = UnitLabels("kg", "lb", "m", "km", "mi", "ft", reps = "reps", rep = "rep")

    private fun formatter(
        system: UnitSystem = UnitSystem.METRIC,
        locale: Locale = Locale.US,
    ) = SetFormatter(system, locale, labels)

    private fun set(
        weightKg: Double = 0.0,
        reps: Int = 0,
        distanceMetres: Double = 0.0,
        seconds: Long = 0,
        unit: DistanceUnit = DistanceUnit.METRES,
    ) = WorkoutSet(
        exerciseId = 1,
        date = LocalDate.of(2026, 1, 1),
        weightKg = weightKg,
        reps = reps,
        distanceMetres = distanceMetres,
        durationSeconds = seconds,
        distanceUnit = unit,
    )

    @Test
    fun `weight and reps`() {
        assertEquals("80 kg × 8", formatter().format(set(weightKg = 80.0, reps = 8), ExerciseType.WEIGHT_AND_REPS))
        assertEquals("82.5 kg × 6", formatter().format(set(weightKg = 82.5, reps = 6), ExerciseType.WEIGHT_AND_REPS))
    }

    @Test
    fun `imperial shows pounds`() {
        val text = formatter(UnitSystem.IMPERIAL).format(set(weightKg = 100.0, reps = 5), ExerciseType.WEIGHT_AND_REPS)
        assertEquals("220.46 lb × 5", text)
    }

    @Test
    fun `the locale decides the decimal separator`() {
        val text =
            formatter(
                locale = Locale.GERMANY,
            ).format(set(weightKg = 82.5, reps = 6), ExerciseType.WEIGHT_AND_REPS)
        assertEquals("82,5 kg × 6", text)
    }

    @Test
    fun `distance uses the unit it was entered in`() {
        val km = set(distanceMetres = 5000.0, seconds = 1500, unit = DistanceUnit.KILOMETRES)
        assertEquals("5 km · 25:00", formatter().format(km, ExerciseType.DISTANCE_AND_TIME))

        val miles = set(distanceMetres = 1609.344, seconds = 3725, unit = DistanceUnit.MILES)
        assertEquals("1 mi · 1:02:05", formatter().format(miles, ExerciseType.DISTANCE_AND_TIME))

        val feet = set(distanceMetres = 3.048, unit = DistanceUnit.FEET)
        assertEquals("10 ft", formatter().format(feet, ExerciseType.DISTANCE))
    }

    @Test
    fun `types with one or two other values`() {
        assertEquals(
            "20 kg × 100 m",
            formatter().format(set(weightKg = 20.0, distanceMetres = 100.0), ExerciseType.WEIGHT_AND_DISTANCE),
        )
        assertEquals(
            "20 kg × 1:30",
            formatter().format(set(weightKg = 20.0, seconds = 90), ExerciseType.WEIGHT_AND_TIME),
        )
        assertEquals(
            "12 × 50 m",
            formatter().format(set(reps = 12, distanceMetres = 50.0), ExerciseType.REPS_AND_DISTANCE),
        )
        assertEquals("12 × 0:45", formatter().format(set(reps = 12, seconds = 45), ExerciseType.REPS_AND_TIME))
        assertEquals("60 kg", formatter().format(set(weightKg = 60.0), ExerciseType.WEIGHT))
        assertEquals("15 reps", formatter().format(set(reps = 15), ExerciseType.REPS))
        assertEquals("2:00", formatter().format(set(seconds = 120), ExerciseType.TIME))
    }

    @Test
    fun `one rep is written as 1 rep, every other count as reps`() {
        assertEquals("1 rep", formatter().format(set(reps = 1), ExerciseType.REPS))
        assertEquals("0 reps", formatter().format(set(reps = 0), ExerciseType.REPS))
        assertEquals("2 reps", formatter().format(set(reps = 2), ExerciseType.REPS))
        assertEquals("rep", formatter().repsUnit(1))
        assertEquals("reps", formatter().repsUnit)
    }
}
