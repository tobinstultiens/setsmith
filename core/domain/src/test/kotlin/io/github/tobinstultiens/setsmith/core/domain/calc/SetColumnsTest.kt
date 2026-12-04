package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class SetColumnsTest {
    private val set =
        WorkoutSet(
            exerciseId = 1,
            date = LocalDate.of(2026, 12, 4),
            weightKg = 80.0,
            reps = 8,
            distanceMetres = 5000.0,
            distanceUnit = DistanceUnit.KILOMETRES,
            durationSeconds = 1500,
        )

    private val weight = SetColumnValue.Weight(80.0)
    private val reps = SetColumnValue.Reps(8)
    private val distance = SetColumnValue.Distance(5000.0, DistanceUnit.KILOMETRES)
    private val time = SetColumnValue.Time(1500)

    @Test
    fun `a type with two values lists them as weight, reps, distance, time`() {
        assertEquals(SetColumns(weight, reps), SetColumns.of(set, ExerciseType.WEIGHT_AND_REPS))
        assertEquals(SetColumns(weight, distance), SetColumns.of(set, ExerciseType.WEIGHT_AND_DISTANCE))
        assertEquals(SetColumns(weight, time), SetColumns.of(set, ExerciseType.WEIGHT_AND_TIME))
        assertEquals(SetColumns(reps, distance), SetColumns.of(set, ExerciseType.REPS_AND_DISTANCE))
        assertEquals(SetColumns(reps, time), SetColumns.of(set, ExerciseType.REPS_AND_TIME))
        assertEquals(SetColumns(distance, time), SetColumns.of(set, ExerciseType.DISTANCE_AND_TIME))
    }

    @Test
    fun `a type with one value uses the second column and leaves the first empty`() {
        assertEquals(SetColumns(null, weight), SetColumns.of(set, ExerciseType.WEIGHT))
        assertEquals(SetColumns(null, reps), SetColumns.of(set, ExerciseType.REPS))
        assertEquals(SetColumns(null, distance), SetColumns.of(set, ExerciseType.DISTANCE))
        assertEquals(SetColumns(null, time), SetColumns.of(set, ExerciseType.TIME))
    }

    @Test
    fun `every one of the ten types has kinds that match its columns`() {
        for (type in ExerciseType.entries) {
            val columns = SetColumns.of(set, type)
            assertEquals(type.name, SetColumns.kindsOf(type), columns.kinds)
            val shown = listOfNotNull(columns.first, columns.second).map { it.kind }.toSet()
            val recorded =
                setOfNotNull(
                    SetValueKind.WEIGHT.takeIf { type.hasWeight },
                    SetValueKind.REPS.takeIf { type.hasReps },
                    SetValueKind.DISTANCE.takeIf { type.hasDistance },
                    SetValueKind.TIME.takeIf { type.hasTime },
                )
            assertEquals(type.name, recorded, shown)
        }
    }

    @Test
    fun `a distance keeps the unit it was entered in`() {
        for (unit in DistanceUnit.entries) {
            val columns = SetColumns.of(set.copy(distanceUnit = unit), ExerciseType.DISTANCE)
            assertEquals(SetColumnValue.Distance(5000.0, unit), columns.second)
        }
    }

    @Test
    fun `a blank field of a predefined set is a blank value of its kind`() {
        val columns = SetColumns.of(PredefinedSetValues(reps = 8), ExerciseType.WEIGHT_AND_REPS)
        assertEquals(SetColumnValue.Blank(SetValueKind.WEIGHT), columns.first)
        assertEquals(reps, columns.second)

        val oneValue = SetColumns.of(PredefinedSetValues.Blank, ExerciseType.TIME)
        assertNull(oneValue.first)
        assertEquals(SetColumnValue.Blank(SetValueKind.TIME), oneValue.second)
    }

    @Test
    fun `a predefined distance without a unit counts as metres`() {
        val columns = SetColumns.of(PredefinedSetValues(distanceMetres = 400.0), ExerciseType.DISTANCE)
        assertEquals(SetColumnValue.Distance(400.0, DistanceUnit.METRES), columns.second)
    }
}
