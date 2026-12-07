package io.github.tobinstultiens.setsmith.core.ui.format

import io.github.tobinstultiens.setsmith.core.domain.calc.SetColumns
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class SetColumnFormatterTest {
    private val ranges = RangeFormats("%1\$d–%2\$d", "%1\$d to %2\$d")

    private val labels = UnitLabels("kg", "lb", "m", "km", "mi", "ft", reps = "reps", rep = "rep")

    private fun formatter(
        system: UnitSystem = UnitSystem.METRIC,
        locale: Locale = Locale.US,
    ) = SetColumnFormatter(SetValueFormat(system, locale, labels), blank = "–", ranges = ranges)

    private fun set(
        weightKg: Double = 80.0,
        distanceMetres: Double = 5000.0,
        unit: DistanceUnit = DistanceUnit.KILOMETRES,
    ) = WorkoutSet(
        exerciseId = 1,
        date = LocalDate.of(2026, 12, 4),
        weightKg = weightKg,
        reps = 8,
        distanceMetres = distanceMetres,
        distanceUnit = unit,
        durationSeconds = 1500,
    )

    private fun texts(
        type: ExerciseType,
        system: UnitSystem = UnitSystem.METRIC,
        set: WorkoutSet = set(),
    ): List<String?> {
        val result = formatter(system).format(SetColumns.of(set, type))
        return listOf(result.first?.spoken, result.second.spoken)
    }

    @Test
    fun `all ten types in kilograms`() {
        assertEquals(listOf("80 kg", "8 reps"), texts(ExerciseType.WEIGHT_AND_REPS))
        assertEquals(listOf("5 km", "25:00"), texts(ExerciseType.DISTANCE_AND_TIME))
        assertEquals(listOf("80 kg", "5 km"), texts(ExerciseType.WEIGHT_AND_DISTANCE))
        assertEquals(listOf("80 kg", "25:00"), texts(ExerciseType.WEIGHT_AND_TIME))
        assertEquals(listOf("8 reps", "5 km"), texts(ExerciseType.REPS_AND_DISTANCE))
        assertEquals(listOf("8 reps", "25:00"), texts(ExerciseType.REPS_AND_TIME))
        assertEquals(listOf(null, "80 kg"), texts(ExerciseType.WEIGHT))
        assertEquals(listOf(null, "8 reps"), texts(ExerciseType.REPS))
        assertEquals(listOf(null, "5 km"), texts(ExerciseType.DISTANCE))
        assertEquals(listOf(null, "25:00"), texts(ExerciseType.TIME))
    }

    @Test
    fun `the weight of every type that has one is shown in pounds in imperial`() {
        val pounds = UnitSystem.IMPERIAL
        assertEquals(listOf("176.37 lb", "8 reps"), texts(ExerciseType.WEIGHT_AND_REPS, pounds))
        assertEquals(listOf("176.37 lb", "5 km"), texts(ExerciseType.WEIGHT_AND_DISTANCE, pounds))
        assertEquals(listOf("176.37 lb", "25:00"), texts(ExerciseType.WEIGHT_AND_TIME, pounds))
        assertEquals(listOf(null, "176.37 lb"), texts(ExerciseType.WEIGHT, pounds))
        // Types without a weight do not change.
        assertEquals(listOf("8 reps", "25:00"), texts(ExerciseType.REPS_AND_TIME, pounds))
        assertEquals(listOf(null, "25:00"), texts(ExerciseType.TIME, pounds))
    }

    @Test
    fun `a distance is shown in the unit it was entered in`() {
        val expected =
            mapOf(
                DistanceUnit.METRES to "5000 m",
                DistanceUnit.KILOMETRES to "5 km",
                DistanceUnit.MILES to "3.11 mi",
                DistanceUnit.FEET to "16404.2 ft",
            )
        for ((unit, text) in expected) {
            assertEquals(unit.name, listOf(null, text), texts(ExerciseType.DISTANCE, set = set(unit = unit)))
        }
    }

    @Test
    fun `the number and the unit are apart, and a time has no unit`() {
        val columns = formatter().format(SetColumns.of(set(weightKg = 1000.0), ExerciseType.WEIGHT_AND_REPS))
        assertEquals(SetColumnText("1000", "kg"), columns.first)
        assertEquals(SetColumnText("8", "reps"), columns.second)

        val time = formatter().format(SetColumns.of(set().copy(durationSeconds = 359_999), ExerciseType.TIME))
        assertNull(time.first)
        assertEquals(SetColumnText("99:59:59", ""), time.second)
    }

    @Test
    fun `the locale's decimal separator is used`() {
        val columns =
            formatter(
                locale = Locale.GERMANY,
            ).format(SetColumns.of(set(weightKg = 82.5), ExerciseType.WEIGHT))
        assertEquals(SetColumnText("82,5", "kg"), columns.second)
    }

    @Test
    fun `a blank field of a predefined set is the blank text`() {
        val columns = formatter().format(SetColumns.of(PredefinedSetValues(reps = 8), ExerciseType.WEIGHT_AND_REPS))
        assertEquals(SetColumnText("–"), columns.first)
        assertEquals(SetColumnText("8", "reps"), columns.second)
    }

    @Test
    fun `the pieces match the running text of a set`() {
        // The running text "80 kg × 8" and the columns come from the same SetValueFormat.
        val format = SetValueFormat(UnitSystem.METRIC, Locale.US, labels)
        assertEquals("82.5", format.weightNumber(82.5))
        assertEquals("kg", format.weightUnit)
        assertEquals("1:05:30", format.time(3930))
    }

    @Test
    fun `one rep is a rep and every other count is reps, in what is shown and what is spoken`() {
        for ((reps, unit) in mapOf(0 to "reps", 1 to "rep", 2 to "reps", 12 to "reps")) {
            val columns = formatter().format(SetColumns.of(set().copy(reps = reps), ExerciseType.WEIGHT_AND_REPS))
            assertEquals(SetColumnText("$reps", unit), columns.second)
            assertEquals("$reps $unit", columns.second.spoken)
        }
    }

    @Test
    fun `the unit of a field without a count stays plural`() {
        val range = formatter().format(SetColumns.of(PredefinedSetValues(reps = 8), ExerciseType.REPS))
        assertEquals("8 reps", range.second.spoken)
        assertEquals("reps", SetValueFormat(UnitSystem.METRIC, Locale.US, labels).repsUnit)
        assertEquals("rep", SetValueFormat(UnitSystem.METRIC, Locale.US, labels).repsUnit(1))
    }
}
