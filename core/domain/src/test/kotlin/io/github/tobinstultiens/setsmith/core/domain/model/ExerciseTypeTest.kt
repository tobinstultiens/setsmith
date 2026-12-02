package io.github.tobinstultiens.setsmith.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ExerciseTypeTest {
    @Test
    fun `there are exactly the ten exercise types`() {
        assertEquals(10, ExerciseType.entries.size)
    }

    @Test
    fun `each type records the fields its name says`() {
        val fieldsByType =
            ExerciseType.entries.associateWith { type ->
                buildList {
                    if (type.hasWeight) add("weight")
                    if (type.hasReps) add("reps")
                    if (type.hasDistance) add("distance")
                    if (type.hasTime) add("time")
                }
            }

        assertEquals(
            mapOf(
                ExerciseType.WEIGHT_AND_REPS to listOf("weight", "reps"),
                ExerciseType.DISTANCE_AND_TIME to listOf("distance", "time"),
                ExerciseType.WEIGHT_AND_DISTANCE to listOf("weight", "distance"),
                ExerciseType.WEIGHT_AND_TIME to listOf("weight", "time"),
                ExerciseType.REPS_AND_DISTANCE to listOf("reps", "distance"),
                ExerciseType.REPS_AND_TIME to listOf("reps", "time"),
                ExerciseType.WEIGHT to listOf("weight"),
                ExerciseType.REPS to listOf("reps"),
                ExerciseType.DISTANCE to listOf("distance"),
                ExerciseType.TIME to listOf("time"),
            ),
            fieldsByType,
        )
    }

    @Test
    fun `a new set is a normal set without parent`() {
        val set = WorkoutSet(exerciseId = 1, date = LocalDate.of(2026, 1, 15))

        assertEquals(SetType.NORMAL, set.setType)
        assertEquals(null, set.parentSetId)
    }
}
