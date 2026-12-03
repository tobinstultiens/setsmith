package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseRemoval
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ExerciseReplacementTest {
    private val day = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val incline = Exercise(id = 2, name = "Incline", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val run = Exercise(id = 3, name = "Run", categoryId = 2, type = ExerciseType.DISTANCE_AND_TIME)

    private fun set(
        id: Long,
        exerciseId: Long,
        order: Int,
        position: Int,
    ) = WorkoutSet(id = id, exerciseId = exerciseId, date = day, order = order, exercisePosition = position)

    @Test
    fun `only an exercise of the same type that is not the exercise itself may replace it`() {
        assertTrue(ExerciseReplacement.isAllowed(bench, incline))
        assertFalse(ExerciseReplacement.isAllowed(bench, run))
        assertFalse(ExerciseReplacement.isAllowed(bench, bench))
        for (from in ExerciseType.entries) {
            for (to in ExerciseType.entries) {
                assertEquals(
                    from == to,
                    ExerciseReplacement.isAllowed(bench.copy(type = from), incline.copy(type = to)),
                )
            }
        }
    }

    @Test
    fun `the picker offers exactly the allowed replacements`() {
        val filter = ExerciseReplacement.candidates(bench)

        assertEquals(listOf(incline), filter.apply(listOf(bench, incline, run)))
        assertTrue(filter.isLimited)
        assertEquals(listOf(bench, incline, run), ExerciseFilter().apply(listOf(bench, incline, run)))
        assertFalse(ExerciseFilter().isLimited)
    }

    @Test
    fun `into an exercise without sets that day the sets keep their order and the replaced exercise's place`() {
        val daySets = listOf(set(10, 3, 1, 0), set(11, 1, 2, 1), set(12, 1, 1, 1), set(13, 4, 1, 2))

        assertEquals(
            listOf(SetMove(12, 1, 1), SetMove(11, 2, 1)),
            ExerciseReplacement.moves(daySets, replacedId = 1, replacementId = 2),
        )
    }

    @Test
    fun `into an exercise that already has sets that day they follow its sets and it keeps its own place`() {
        // Bench (1) is second, incline (2) is first with two sets.
        val daySets = listOf(set(20, 2, 1, 0), set(21, 2, 2, 0), set(22, 1, 1, 1), set(23, 1, 2, 1))

        assertEquals(
            listOf(SetMove(22, 3, 0), SetMove(23, 4, 0)),
            ExerciseReplacement.moves(daySets, replacedId = 1, replacementId = 2),
        )
    }

    @Test
    fun `nothing moves without sets of the replaced exercise or onto itself`() {
        val daySets = listOf(set(20, 2, 1, 0))

        assertEquals(emptyList<SetMove>(), ExerciseReplacement.moves(daySets, replacedId = 1, replacementId = 2))
        assertEquals(emptyList<SetMove>(), ExerciseReplacement.moves(daySets, replacedId = 2, replacementId = 2))
    }

    @Test
    fun `deleting counts the exercises, sets and comments of the day that go`() {
        val daySets =
            listOf(
                set(1, 1, 1, 0).copy(comment = "Easy"),
                set(2, 1, 2, 0),
                set(3, 2, 1, 1).copy(comment = "Shoulder"),
                set(4, 3, 1, 2),
            )

        assertEquals(WorkoutExerciseRemoval(2, 3, 2), WorkoutRemoval.of(daySets, listOf(1, 2, 99)))
        assertEquals(WorkoutExerciseRemoval(0, 0, 0), WorkoutRemoval.of(daySets, emptyList()))
        assertEquals(WorkoutExerciseRemoval(1, 1, 0), WorkoutRemoval.of(daySets, listOf(3, 3)))
    }
}
