package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.MoveRefusal
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDaySnapshot
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Moving a day's workout to another date (LOG-08). */
class WorkoutMoveTest {
    private val from = LocalDate.of(2026, 12, 2)
    private val to = LocalDate.of(2026, 12, 4)

    private fun set(
        id: Long,
        exerciseId: Long,
        order: Int,
        position: Int,
        date: LocalDate = from,
    ) = WorkoutSet(id = id, exerciseId = exerciseId, date = date, order = order, exercisePosition = position)

    @Test
    fun `the plan states what moves and what the target day holds`() {
        val plan =
            WorkoutMove.plan(
                from,
                to,
                listOf(set(3, 1, 1, 0), set(1, 1, 2, 0), set(2, 2, 1, 1)),
                "Heavy",
                listOf(set(9, 5, 1, 0, to)),
                null,
            )

        assertEquals(WorkoutDaySnapshot(listOf(1, 2, 3), exerciseCount = 2, comment = "Heavy"), plan.moved)
        assertEquals(WorkoutDaySnapshot(listOf(9), exerciseCount = 1, comment = null), plan.target)
        assertTrue(WorkoutMove.needsConfirmation(plan))
        assertNull(WorkoutMove.refusal(plan))
    }

    @Test
    fun `an empty target day needs no confirmation, a target with only a comment does`() {
        val sets = listOf(set(1, 1, 1, 0))

        assertFalse(WorkoutMove.needsConfirmation(WorkoutMove.plan(from, to, sets, null, emptyList(), null)))
        assertTrue(WorkoutMove.needsConfirmation(WorkoutMove.plan(from, to, sets, null, emptyList(), "Rest day")))
    }

    @Test
    fun `the same day, or a day without sets, cannot be moved`() {
        val sets = listOf(set(1, 1, 1, 0))

        assertEquals(MoveRefusal.SAME_DAY, WorkoutMove.refusal(WorkoutMove.plan(from, from, sets, null, sets, null)))
        assertEquals(
            "a comment alone is not a workout",
            MoveRefusal.NOTHING_TO_MOVE,
            WorkoutMove.refusal(WorkoutMove.plan(from, to, emptyList(), "Only a comment", emptyList(), null)),
        )
    }

    @Test
    fun `the comments are joined with the target's first and a line break, or one of them is kept`() {
        assertEquals("Target\nMoved", WorkoutMove.joinedComment("Target", "Moved"))
        assertEquals("Target", WorkoutMove.joinedComment("Target", null))
        assertEquals("Moved", WorkoutMove.joinedComment(null, "Moved"))
        assertNull(WorkoutMove.joinedComment(null, null))
    }

    @Test
    fun `a joined comment up to the length limit is kept whole, one character more refuses the move`() {
        val sets = listOf(set(1, 1, 1, 0))
        val target = "t".repeat(600)
        val fits = "m".repeat(CommentText.MAX_LENGTH - 600 - 1)
        val plan = WorkoutMove.plan(from, to, sets, fits, emptyList(), target)

        assertEquals(CommentText.MAX_LENGTH, WorkoutMove.joinedComment(plan)!!.length)
        assertEquals("$target\n$fits", WorkoutMove.joinedComment(plan))
        assertNull(WorkoutMove.refusal(plan))

        val tooLong = WorkoutMove.plan(from, to, sets, fits + "m", emptyList(), target)
        assertEquals(MoveRefusal.COMMENT_TOO_LONG, WorkoutMove.refusal(tooLong))
        // Two comments each at the limit can never be joined without dropping text.
        val full = "x".repeat(CommentText.MAX_LENGTH)
        assertEquals(
            MoveRefusal.COMMENT_TOO_LONG,
            WorkoutMove.refusal(WorkoutMove.plan(from, to, sets, full, emptyList(), full)),
        )
        // A moved comment at the limit onto a day without one moves as it is.
        assertNull(WorkoutMove.refusal(WorkoutMove.plan(from, to, sets, full, emptyList(), null)))
    }

    @Test
    fun `moved sets keep their ids and land by the landing rule in the source day's order`() {
        // Source: exercise 2 first (position 0), then 1; the target already has 1 (at 0) and 7 (at 1).
        val fromSets = listOf(set(1, 1, 1, 1), set(2, 2, 1, 0), set(3, 1, 2, 1), set(4, 2, 2, 0))
        val toSets = listOf(set(10, 1, 1, 0, to), set(11, 1, 2, 0, to), set(12, 7, 1, 1, to))

        val moves = WorkoutMove.moves(fromSets, toSets)

        assertEquals(
            listOf(
                SetMove(2, order = 1, exercisePosition = 2),
                SetMove(4, order = 2, exercisePosition = 2),
                SetMove(1, order = 3, exercisePosition = 0),
                SetMove(3, order = 4, exercisePosition = 0),
            ),
            moves,
        )
    }

    @Test
    fun `onto an empty day the moved workout keeps its exercise order, numbered afresh`() {
        val fromSets = listOf(set(1, 1, 2, 3), set(2, 2, 5, 1), set(3, 1, 4, 3))

        assertEquals(
            listOf(SetMove(2, 1, 0), SetMove(1, 1, 1), SetMove(3, 2, 1)),
            WorkoutMove.moves(fromSets, emptyList()),
        )
    }
}
