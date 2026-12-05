package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.MoveRefusal
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Moving part of a workout (GAP-02): the plan with the unticked sets kept on the day ([WorkoutMove.plan]) and what
 * the move writes ([WorkoutMoveWrites]): where the moved sets land, how the source day closes ranks, the supersets on
 * both days, the comment and time, the exercises whose records are rebuilt, and that nothing kept is the whole move.
 */
class PartialWorkoutMoveTest {
    private val from = LocalDate.of(2026, 12, 2)
    private val to = LocalDate.of(2026, 12, 4)

    private fun set(
        id: Long,
        exerciseId: Long,
        order: Int,
        position: Int,
        date: LocalDate = from,
    ) = WorkoutSet(id = id, exerciseId = exerciseId, date = date, order = order, exercisePosition = position)

    private fun superset(
        id: Long,
        vararg exerciseIds: Long,
        date: LocalDate = from,
        name: String = "Arms",
    ) = Superset(id = id, date = date, name = name, color = RED, exerciseIds = exerciseIds.toList())

    private val time =
        WorkoutTime(from, TimePoint(Instant.parse("2026-12-02T17:00:00Z"), ZoneOffset.UTC), null)

    /** Bench (1) with sets 1, 2, 3, squat (2) with 4, 5, row (3) with 6: positions 0, 1, 2. */
    private val day =
        listOf(
            set(1, 1, 1, 0),
            set(2, 1, 2, 0),
            set(3, 1, 3, 0),
            set(4, 2, 1, 1),
            set(5, 2, 2, 1),
            set(6, 3, 1, 2),
        )

    private fun writes(
        kept: Set<Long>,
        toSets: List<WorkoutSet> = emptyList(),
        fromSupersets: List<Superset> = emptyList(),
        toSupersets: List<Superset> = emptyList(),
        fromSets: List<WorkoutSet> = day,
    ) = WorkoutMoveWrites.of(fromSets, kept, toSets, fromSupersets, toSupersets)

    // The plan.

    @Test
    fun `the plan moves the ticked sets only, keeps the unticked, and states what moves`() {
        val plan = WorkoutMove.plan(from, to, day, "Heavy", emptyList(), null, kept = setOf(6, 2, 99))

        assertEquals(listOf(1L, 3, 4, 5), plan.moved.setIds)
        assertEquals(2, plan.moved.exerciseCount)
        assertEquals("an id that is not on the day is ignored", listOf(2L, 6), plan.kept)
        assertFalse(plan.isWholeWorkout)
        assertNull(WorkoutMove.refusal(plan))
    }

    @Test
    fun `the workout comment and time move only when everything is ticked`() {
        val part = WorkoutMove.plan(from, to, day, "Heavy", emptyList(), "Rest after", fromTime = time, kept = setOf(6))
        assertNull(part.moved.comment)
        assertNull(part.moved.time)
        assertEquals("the target day's comment stays as it is", "Rest after", WorkoutMove.joinedComment(part))
        assertFalse("no time is dropped", WorkoutMove.dropsMovedTime(part))
        assertNull("no time arrives", WorkoutMove.timeAfter(part))

        val whole = WorkoutMove.plan(from, to, day, "Heavy", emptyList(), "Rest after", fromTime = time)
        assertTrue(whole.isWholeWorkout)
        assertEquals("Heavy", whole.moved.comment)
        assertEquals(time, whole.moved.time)
        assertEquals("Rest after\nHeavy", WorkoutMove.joinedComment(whole))
    }

    @Test
    fun `a comment too long to join does not refuse a move of part of the workout, which leaves the comment`() {
        val full = "x".repeat(CommentText.MAX_LENGTH)
        val part = WorkoutMove.plan(from, to, day, full, emptyList(), full, kept = setOf(1))
        assertNull(WorkoutMove.refusal(part))
        assertEquals(
            MoveRefusal.COMMENT_TOO_LONG,
            WorkoutMove.refusal(WorkoutMove.plan(from, to, day, full, emptyList(), full)),
        )
    }

    @Test
    fun `with nothing ticked there is nothing to move, and the same day is refused`() {
        val nothing = WorkoutMove.plan(from, to, day, "Heavy", emptyList(), null, kept = day.map { it.id }.toSet())
        assertEquals(MoveRefusal.NOTHING_TO_MOVE, WorkoutMove.refusal(nothing))
        assertTrue(nothing.moved.setIds.isEmpty())

        val same = WorkoutMove.plan(from, from, day, null, day, null, kept = setOf(1))
        assertEquals(MoveRefusal.SAME_DAY, WorkoutMove.refusal(same))
    }

    @Test
    fun `a set logged since the review was opened is ticked, like the review shows it`() {
        val seen = WorkoutMove.plan(from, to, day, null, emptyList(), null, kept = setOf(6))
        val now = WorkoutMove.plan(from, to, day + set(7, 3, 2, 2), null, emptyList(), null, kept = seen.kept.toSet())
        assertEquals(listOf(1L, 2, 3, 4, 5, 7), now.moved.setIds)
        assertTrue("the move asks again", seen != now)
    }

    // What is written: sets and order.

    @Test
    fun `one set moved onto an empty day, and the exercise exists on both days afterwards`() {
        val writes = writes(kept = setOf(1, 3, 4, 5, 6))

        assertEquals(listOf(SetMove(2, order = 1, exercisePosition = 0)), writes.moves)
        // Bench closes ranks: 1 and 3 are numbered 1 and 2; nothing else changes.
        assertEquals(listOf(SetMove(3, order = 2, exercisePosition = 0)), writes.sourceOrder)
        assertEquals(listOf(1L), writes.recordExerciseIds)
    }

    @Test
    fun `one whole exercise moved, the source day's exercises after it move up, their sets keep their numbers`() {
        val writes = writes(kept = setOf(1, 2, 3, 6))

        assertEquals(listOf(SetMove(4, 1, 0), SetMove(5, 2, 0)), writes.moves)
        assertEquals("the row moves up from 2 to 1", listOf(SetMove(6, 1, 1)), writes.sourceOrder)
    }

    @Test
    fun `several exercises land after the target day's own in the source day's order, numbered afresh`() {
        // The target has the row (at 0) and the press (7, at 1).
        val target = listOf(set(20, 3, 1, 0, to), set(21, 7, 1, 1, to))
        val writes = writes(kept = setOf(1, 6), toSets = target)

        assertEquals(
            listOf(SetMove(2, 1, 2), SetMove(3, 2, 2), SetMove(4, 1, 3), SetMove(5, 2, 3)),
            writes.moves,
        )
        assertEquals("the row moves up to 1", listOf(SetMove(6, 1, 1)), writes.sourceOrder)
        assertEquals(listOf(1L, 2), writes.recordExerciseIds)
    }

    @Test
    fun `sets of an exercise the target day already has follow its own sets there`() {
        // The target has two bench sets (orders 1 and 2) at position 1, after a press at 0.
        val target = listOf(set(20, 7, 1, 0, to), set(21, 1, 1, 1, to), set(22, 1, 2, 1, to))
        val writes = writes(kept = setOf(1, 4, 5, 6), toSets = target)

        assertEquals(listOf(SetMove(2, 3, 1), SetMove(3, 4, 1)), writes.moves)
    }

    @Test
    fun `the remaining sets close ranks in their order and a gap in the positions closes too`() {
        // Bench at 0 with orders 2, 5, 9; the run at 4 (a gap left by an earlier delete).
        val gappy = listOf(set(1, 1, 2, 0), set(2, 1, 5, 0), set(3, 1, 9, 0), set(4, 9, 1, 4))
        val writes = writes(kept = setOf(1, 3, 4), fromSets = gappy)

        assertEquals(
            listOf(SetMove(1, 1, 0), SetMove(3, 2, 0), SetMove(4, 1, 1)),
            writes.sourceOrder,
        )
    }

    @Test
    fun `moved sets keep their ids and the writes touch nothing but date, order and position`() {
        val writes = writes(kept = setOf(2, 4))

        assertEquals(listOf(1L, 3, 5, 6), writes.moves.map { it.setId })
        assertTrue(writes.sourceOrder.all { it.setId in setOf(2L, 4L) })
    }

    // Supersets.

    @Test
    fun `a superset moved completely stays a superset, the same one, on the target day`() {
        val arms = superset(10, 1, 2)
        val writes = writes(kept = setOf(6), fromSupersets = listOf(arms))

        assertEquals(listOf(SupersetMoveStep.Moved(10, leaving = emptyList())), writes.supersets)
        assertTrue(writes.created.isEmpty())
    }

    @Test
    fun `two of three exercises moved, the superset goes with them, the third stays on the day without it`() {
        val arms = superset(10, 1, 2, 3)
        val writes = writes(kept = setOf(6), fromSupersets = listOf(arms))

        assertEquals(listOf(SupersetMoveStep.Moved(10, leaving = listOf(3L))), writes.supersets)
        assertTrue(writes.created.isEmpty())
    }

    @Test
    fun `one of two exercises moved, too small on both days, the superset is dissolved`() {
        val arms = superset(10, 1, 2)
        val writes = writes(kept = setOf(4, 5, 6), fromSupersets = listOf(arms))

        assertEquals(listOf(SupersetMoveStep.Dissolved(10)), writes.supersets)
        assertTrue(writes.created.isEmpty())
    }

    @Test
    fun `one of three exercises moved, the superset stays with the other two, the moved one arrives alone`() {
        val arms = superset(10, 1, 2, 3)
        val writes = writes(kept = setOf(1, 2, 3, 6), fromSupersets = listOf(arms))

        assertEquals(listOf(SupersetMoveStep.Stays(10, leaving = listOf(2L))), writes.supersets)
        assertTrue(writes.created.isEmpty())
    }

    @Test
    fun `some sets of a member moved, it stays in the superset on the day and arrives alone on the target`() {
        val arms = superset(10, 1, 2)
        val writes = writes(kept = setOf(1, 2, 4, 5, 6), fromSupersets = listOf(arms))

        assertEquals(listOf(SupersetMoveStep.Stays(10, leaving = emptyList())), writes.supersets)
        assertTrue(writes.created.isEmpty())
        assertEquals(listOf(SetMove(3, 1, 0)), writes.moves)
    }

    @Test
    fun `some sets of two members moved, the superset stays and the two make a copy of it on the target day`() {
        val arms = superset(10, 1, 2)
        val writes = writes(kept = setOf(1, 4, 6), fromSupersets = listOf(arms))

        assertEquals(listOf(SupersetMoveStep.Stays(10, leaving = emptyList())), writes.supersets)
        assertEquals(listOf(CarriedSuperset(arms, listOf(1L, 2L))), writes.created)
    }

    @Test
    fun `some sets of one member and all of two others moved, the superset goes, the member stays behind alone`() {
        val arms = superset(10, 1, 2, 3)
        val writes = writes(kept = setOf(1), fromSupersets = listOf(arms))

        assertEquals(listOf(SupersetMoveStep.Moved(10, leaving = emptyList())), writes.supersets)
    }

    @Test
    fun `a member already in a superset of the target day stays there and leaves the moved one`() {
        val arms = superset(10, 1, 2, 3)
        val there = superset(30, 2, 8, date = to, name = "There")
        val target = listOf(set(20, 2, 1, 0, to), set(21, 8, 1, 1, to))
        val writes =
            writes(kept = emptySet(), toSets = target, fromSupersets = listOf(arms), toSupersets = listOf(there))

        assertEquals(listOf(SupersetMoveStep.Moved(10, leaving = listOf(2L))), writes.supersets)
    }

    @Test
    fun `the remaining members of a superset that stays are kept together on the source day`() {
        // A superset of bench (0) and row (2) with the squat (1) between them, as a stale order could leave it: the
        // closed ranks put the members together where the first one is.
        val arms = superset(10, 1, 3)
        val writes = writes(kept = setOf(1, 4, 6), fromSupersets = listOf(arms))

        // Bench 0, row 1 (with bench), squat 2.
        assertEquals(
            listOf(SetMove(6, 1, 1), SetMove(4, 1, 2)),
            writes.sourceOrder.sortedBy { it.exercisePosition },
        )
    }

    // The whole workout.

    @Test
    fun `with nothing kept the writes are those of the whole move`() {
        val target = listOf(set(20, 2, 1, 0, to), set(21, 8, 1, 1, to))
        val fromSupersets = listOf(superset(10, 1, 2), superset(11, 3, 9))
        val toSupersets = listOf(superset(30, 2, 8, date = to))
        val sets = day + set(7, 9, 1, 3)
        val writes = writes(emptySet(), target, fromSupersets, toSupersets, fromSets = sets)

        assertEquals(WorkoutMove.moves(sets, target), writes.moves)
        assertTrue(writes.sourceOrder.isEmpty())
        assertTrue(writes.created.isEmpty())
        // As the move always did: carried supersets move without the members the target keeps, others dissolve.
        val carried = SupersetTransfer.carried(fromSupersets, sets.map { it.exerciseId }.toSet(), toSupersets)
        assertEquals(listOf(11L), carried.map { it.source.id })
        assertEquals(
            listOf(SupersetMoveStep.Dissolved(10), SupersetMoveStep.Moved(11, leaving = emptyList())),
            writes.supersets,
        )
        assertEquals(WorkoutOrder.exerciseIds(sets), writes.recordExerciseIds)
    }

    private companion object {
        const val RED = 0xFFE53935.toInt()
    }
}
