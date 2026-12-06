package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SetCompletionTest {
    private val day = LocalDate.of(2026, 12, 2)

    /** Sets 1..n of one exercise in order, the ones in [done] ticked. */
    private fun sets(
        count: Int,
        done: Set<Long> = emptySet(),
        exerciseId: Long = 1,
        firstId: Long = 1,
    ) = (0 until count).map { index ->
        WorkoutSet(
            id = firstId + index,
            exerciseId = exerciseId,
            date = day,
            order = index + 1,
            isCompleted = (firstId + index) in done,
        )
    }

    private fun next(
        sets: List<WorkoutSet>,
        ticked: Long,
    ) = SetCompletion.nextSetToSelect(sets, ticked)?.id

    @Test
    fun `progress counts ticked and all sets`() {
        val progress = SetCompletion.progress(sets(3, done = setOf(1, 3)))

        assertEquals(CompletionProgress(completed = 2, total = 3), progress)
        assertEquals(1, progress.remaining)
        assertFalse(progress.isComplete)
        assertTrue(SetCompletion.progress(sets(2, done = setOf(1, 2))).isComplete)
    }

    @Test
    fun `a tick finishes the exercise when every set is ticked and none is still planned`() {
        assertTrue("the last open set", SetCompletion.finishesExercise(sets(3, done = setOf(1, 2)), 3))
        assertTrue("read back already", SetCompletion.finishesExercise(sets(2, done = setOf(1, 2)), 2))
        assertFalse("another set open", SetCompletion.finishesExercise(sets(3, done = setOf(1)), 3))

        // EFF-06: a planned set left means the exercise is not finished, the ticked one itself does not count.
        val plannedLeft = sets(3, done = setOf(1, 2)).map { if (it.id == 3L) it.copy(isPlanned = true) else it }
        assertFalse("set 3 still planned", SetCompletion.finishesExercise(plannedLeft, 2))
        assertTrue("set 3 is the one ticked", SetCompletion.finishesExercise(plannedLeft, 3))

        // A drop has no tick of its own.
        val withDrop =
            sets(2, done = setOf(1)) +
                WorkoutSet(id = 9, exerciseId = 1, date = day, order = 3, setType = SetType.DROP, parentSetId = 2)
        assertTrue("the drop goes with set 2", SetCompletion.finishesExercise(withDrop, 2))
    }

    @Test
    fun `an exercise without sets has no progress and is not complete`() {
        val progress = SetCompletion.progress(emptyList())

        assertEquals(CompletionProgress(0, 0), progress)
        assertFalse(progress.isComplete)
    }

    @Test
    fun `the day lists exercises in the order of their first set and skips none that has sets`() {
        val day =
            sets(2, done = setOf(1), exerciseId = 7, firstId = 1) +
                sets(1, exerciseId = 3, firstId = 3) +
                sets(1, done = setOf(4), exerciseId = 7, firstId = 4)

        assertEquals(
            listOf(
                ExerciseProgress(7, CompletionProgress(2, 3)),
                ExerciseProgress(3, CompletionProgress(0, 1)),
            ),
            SetCompletion.dayProgress(day),
        )
        assertEquals(emptyList<ExerciseProgress>(), SetCompletion.dayProgress(emptyList()))
    }

    @Test
    fun `after a tick the next incomplete set after it is selected`() {
        val sets = sets(4, done = setOf(1, 2))

        assertEquals(3L, next(sets, ticked = 2))
    }

    @Test
    fun `a set that is ticked already is skipped`() {
        val sets = sets(4, done = setOf(1, 3))

        assertEquals(4L, next(sets, ticked = 2))
    }

    @Test
    fun `when none follows the first incomplete set is selected`() {
        val sets = sets(4, done = setOf(1, 4))

        assertEquals(2L, next(sets, ticked = 4))
    }

    @Test
    fun `the ticked set counts as complete even if the list was read before the tick`() {
        val sets = sets(3)

        assertEquals(2L, next(sets, ticked = 1))
        assertEquals(1L, next(sets, ticked = 3))
    }

    @Test
    fun `ticking the only incomplete set selects nothing`() {
        assertNull(next(sets(3, done = setOf(1, 3)), ticked = 2))
        assertNull(next(sets(1), ticked = 1))
        assertNull(next(emptyList(), ticked = 1))
    }

    private fun exercise(
        id: Long,
        completed: Int,
        total: Int,
    ) = ExerciseProgress(id, CompletionProgress(completed, total))

    @Test
    fun `the next exercise is the next one after the current with sets left`() {
        val day = listOf(exercise(1, 3, 3), exercise(2, 3, 3), exercise(3, 1, 3), exercise(4, 0, 3))

        assertEquals(3L, SetCompletion.nextExerciseWithIncompleteSets(day, currentExerciseId = 2))
        assertEquals(3L, SetCompletion.nextExerciseWithIncompleteSets(day, currentExerciseId = 1))
    }

    @Test
    fun `it wraps around to earlier exercises`() {
        val day = listOf(exercise(1, 0, 3), exercise(2, 3, 3), exercise(3, 3, 3))

        assertEquals(1L, SetCompletion.nextExerciseWithIncompleteSets(day, currentExerciseId = 3))
    }

    @Test
    fun `it prefers a later exercise over an earlier one`() {
        val day = listOf(exercise(1, 0, 3), exercise(2, 3, 3), exercise(3, 0, 3))

        assertEquals(3L, SetCompletion.nextExerciseWithIncompleteSets(day, currentExerciseId = 2))
    }

    @Test
    fun `nothing is offered when no exercise has sets left`() {
        val day = listOf(exercise(1, 3, 3), exercise(2, 2, 2))

        assertNull(SetCompletion.nextExerciseWithIncompleteSets(day, currentExerciseId = 1))
    }

    @Test
    fun `a single exercise never offers itself`() {
        assertNull(SetCompletion.nextExerciseWithIncompleteSets(listOf(exercise(1, 1, 3)), currentExerciseId = 1))
        assertNull(SetCompletion.nextExerciseWithIncompleteSets(emptyList(), currentExerciseId = 1))
    }

    @Test
    fun `an exercise with no sets is skipped`() {
        val day = listOf(exercise(1, 3, 3), exercise(2, 0, 0), exercise(3, 0, 2))

        assertEquals(3L, SetCompletion.nextExerciseWithIncompleteSets(day, currentExerciseId = 1))
    }

    @Test
    fun `a current exercise that is not in the day starts at the first exercise`() {
        val day = listOf(exercise(1, 3, 3), exercise(2, 0, 3))

        assertEquals(2L, SetCompletion.nextExerciseWithIncompleteSets(day, currentExerciseId = 9))
    }
}
