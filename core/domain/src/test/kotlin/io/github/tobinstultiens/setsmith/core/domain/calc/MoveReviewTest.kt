package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDaySnapshot
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMovePlan
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** What the move review says about the workout comment and time, and when a partial move became the whole one. */
class MoveReviewTest {
    private val day = LocalDate.of(2026, 12, 2)

    @Test
    fun `with every set ticked the line names only what the day has`() {
        assertEquals(MoveReviewNote.WHOLE_COMMENT_AND_TIME, MoveReview.note(true, DayExtras.COMMENT_AND_TIME))
        assertEquals(MoveReviewNote.WHOLE_COMMENT, MoveReview.note(true, DayExtras.COMMENT))
        assertEquals(MoveReviewNote.WHOLE_TIME, MoveReview.note(true, DayExtras.TIME))
        assertNull("no sentence at all for a day with neither", MoveReview.note(true, DayExtras.NEITHER))
    }

    @Test
    fun `with a set unticked the line names only what stays`() {
        assertEquals(MoveReviewNote.PART_COMMENT_AND_TIME, MoveReview.note(false, DayExtras.COMMENT_AND_TIME))
        assertEquals(MoveReviewNote.PART_COMMENT, MoveReview.note(false, DayExtras.COMMENT))
        assertEquals(MoveReviewNote.PART_TIME, MoveReview.note(false, DayExtras.TIME))
        assertEquals(MoveReviewNote.PART_ONLY_SETS, MoveReview.note(false, DayExtras.NEITHER))
    }

    @Test
    fun `the extras of a day come from its comment and time`() {
        val time = WorkoutTime(day, TimePoint(Instant.parse("2026-12-02T10:00:00Z"), ZoneOffset.UTC))
        assertEquals(DayExtras.COMMENT_AND_TIME, DayExtras.of(WorkoutDaySnapshot(listOf(1), 1, "Heavy", time = time)))
        assertEquals(DayExtras.COMMENT, DayExtras.of(WorkoutDaySnapshot(listOf(1), 1, "Heavy")))
        assertEquals(DayExtras.TIME, DayExtras.of(WorkoutDaySnapshot(listOf(1), 1, null, time = time)))
        assertEquals(DayExtras.NEITHER, DayExtras.of(WorkoutDaySnapshot(listOf(1), 1, null)))
    }

    private fun plan(kept: List<Long>) =
        WorkoutMovePlan(
            from = day,
            to = day.plusDays(1),
            moved = WorkoutDaySnapshot(listOf(1), 1, null),
            target = WorkoutDaySnapshot(emptyList(), 0, null),
            kept = kept,
        )

    @Test
    fun `a partial move is the whole one only once its kept sets are gone`() {
        assertTrue(MoveReview.becameWhole(plan(kept = listOf(2)), plan(kept = emptyList())))
        assertFalse("still partial", MoveReview.becameWhole(plan(kept = listOf(2)), plan(kept = listOf(2))))
        assertFalse("whole from the start", MoveReview.becameWhole(plan(kept = emptyList()), plan(kept = emptyList())))
        assertFalse("never the other way", MoveReview.becameWhole(plan(emptyList()), plan(listOf(3))))
    }
}
