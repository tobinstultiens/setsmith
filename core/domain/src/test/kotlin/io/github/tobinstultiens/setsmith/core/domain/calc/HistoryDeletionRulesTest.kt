package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class HistoryDeletionRulesTest {
    private val mon = LocalDate.of(2026, 11, 30)
    private val tue = mon.plusDays(1)
    private val wed = mon.plusDays(2)
    private val thu = mon.plusDays(3)
    private val fri = mon.plusDays(4)

    private fun set(
        exerciseId: Long,
        date: LocalDate,
        comment: String = "",
    ) = WorkoutSet(exerciseId = exerciseId, date = date, comment = comment)

    // Bench (1) on Monday, Tuesday and Thursday; squat (2) on Tuesday and Wednesday. Comments on Monday,
    // Wednesday and Friday, which has no sets.
    private val sets =
        listOf(
            set(1, mon, "felt easy"),
            set(1, mon),
            set(1, tue),
            set(2, tue, "deep"),
            set(2, wed),
            set(1, thu, "last one"),
        )
    private val comments =
        listOf(WorkoutComment(mon, "short"), WorkoutComment(wed, "tired"), WorkoutComment(fri, "rest"))

    @Test
    fun `all history covers every set and every workout comment, also of days without sets`() {
        val coverage = HistoryCoverage.of(HistoryScope.All)

        assertTrue(sets.all(coverage::coversSet))
        assertTrue(comments.all(coverage::coversWorkoutComment))
        assertNull(coverage.marksToRebuild)
        assertEquals(
            HistoryCounts(sets = 6, setsWithComments = 3, emptiedDays = 4, workoutComments = 3),
            coverage.counts(sets, comments),
        )
    }

    @Test
    fun `a range covers its first and last day and nothing outside`() {
        val coverage = HistoryCoverage.of(HistoryScope.DateRange(tue, thu))

        assertFalse(coverage.coversSet(set(1, mon)))
        assertTrue(coverage.coversSet(set(1, tue)))
        assertTrue(coverage.coversSet(set(1, thu)))
        assertFalse(coverage.coversSet(set(1, fri)))
        assertFalse(coverage.coversWorkoutComment(WorkoutComment(mon, "x")))
        assertTrue(coverage.coversWorkoutComment(WorkoutComment(tue, "x")))
        assertTrue(coverage.coversWorkoutComment(WorkoutComment(thu, "x")))
        assertFalse(coverage.coversWorkoutComment(WorkoutComment(fri, "x")))
        assertNull(coverage.marksToRebuild)
        // Tuesday, Wednesday and Thursday lose all their sets; Wednesday's comment goes with them.
        assertEquals(
            HistoryCounts(sets = 4, setsWithComments = 2, emptiedDays = 3, workoutComments = 1),
            coverage.counts(sets, comments),
        )
    }

    @Test
    fun `a range of one day covers only that day, and a range of days without sets only their comments`() {
        val oneDay = HistoryCoverage.of(HistoryScope.DateRange(wed, wed))
        assertEquals(
            HistoryCounts(sets = 1, setsWithComments = 0, emptiedDays = 1, workoutComments = 1),
            oneDay.counts(sets, comments),
        )

        val restDay = HistoryCoverage.of(HistoryScope.DateRange(fri, fri.plusDays(2)))
        val counts = restDay.counts(sets, comments)
        assertEquals(HistoryCounts(sets = 0, setsWithComments = 0, emptiedDays = 0, workoutComments = 1), counts)
        assertFalse(counts.isEmpty)
    }

    @Test
    fun `one exercise covers only its sets and never a workout comment, also of a day it leaves empty`() {
        val coverage = HistoryCoverage.of(HistoryScope.OneExercise(1))

        assertTrue(coverage.coversSet(set(1, mon)))
        assertFalse(coverage.coversSet(set(2, tue)))
        assertTrue(comments.none(coverage::coversWorkoutComment))
        assertEquals(1L, coverage.marksToRebuild)
        // Monday and Thursday have only bench sets and are left empty; Tuesday keeps its squat set. Monday's comment
        // stays.
        assertEquals(
            HistoryCounts(sets = 4, setsWithComments = 2, emptiedDays = 2, workoutComments = 0),
            coverage.counts(sets, comments),
        )
    }

    @Test
    fun `workout times are covered like workout comments - all and ranges by date, one exercise never`() {
        fun time(date: LocalDate) =
            WorkoutTime(date, TimePoint(date.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC))
        val times = listOf(time(mon), time(wed), time(fri))

        assertEquals(3, HistoryCoverage.of(HistoryScope.All).counts(sets, comments, times).workoutTimes)
        assertEquals(2, HistoryCoverage.of(HistoryScope.DateRange(wed, fri)).counts(sets, comments, times).workoutTimes)
        val oneExercise = HistoryCoverage.of(HistoryScope.OneExercise(1))
        assertTrue(times.none(oneExercise::coversWorkoutTime))
        assertEquals(0, oneExercise.counts(sets, comments, times).workoutTimes)
        val onlyATime = HistoryCoverage.of(HistoryScope.DateRange(fri, fri)).counts(emptyList(), emptyList(), times)
        assertEquals(HistoryCounts(0, 0, 0, 0, workoutTimes = 1), onlyATime)
        assertFalse("a time alone is something to delete", onlyATime.isEmpty)
    }

    @Test
    fun `a choice that covers nothing counts as empty`() {
        val counts = HistoryCoverage.of(HistoryScope.OneExercise(99)).counts(sets, comments)

        assertEquals(HistoryCounts.None, counts)
        assertTrue(counts.isEmpty)
        assertTrue(HistoryCoverage.of(HistoryScope.All).counts(emptyList(), emptyList()).isEmpty)
    }

    @Test
    fun `a range needs both ends, in order, and may be one day`() {
        assertEquals(HistoryRangeProblem.MISSING_START, HistoryDeletionRules.rangeProblem(null, tue))
        assertEquals(HistoryRangeProblem.MISSING_START, HistoryDeletionRules.rangeProblem(null, null))
        assertEquals(HistoryRangeProblem.MISSING_END, HistoryDeletionRules.rangeProblem(tue, null))
        assertEquals(HistoryRangeProblem.END_BEFORE_START, HistoryDeletionRules.rangeProblem(wed, tue))
        assertNull(HistoryDeletionRules.rangeProblem(tue, tue))
        assertNull(HistoryDeletionRules.rangeProblem(tue, wed))

        assertEquals(HistoryScope.DateRange(tue, tue), HistoryDeletionRules.rangeScope(tue, tue))
        assertNull(HistoryDeletionRules.rangeScope(wed, tue))
        assertNull(HistoryDeletionRules.rangeScope(null, tue))
        assertThrows(IllegalArgumentException::class.java) { HistoryScope.DateRange(wed, tue) }
    }

    @Test
    fun `only all history needs the typed word, which must be the word itself`() {
        assertTrue(HistoryDeletionRules.needsTypedWord(HistoryScope.All))
        assertFalse(HistoryDeletionRules.needsTypedWord(HistoryScope.DateRange(tue, wed)))
        assertFalse(HistoryDeletionRules.needsTypedWord(HistoryScope.OneExercise(1)))

        assertTrue(HistoryDeletionRules.isWordTyped("DELETE", "DELETE"))
        assertTrue(HistoryDeletionRules.isWordTyped(" Delete ", "DELETE"))
        assertFalse(HistoryDeletionRules.isWordTyped("", "DELETE"))
        assertFalse(HistoryDeletionRules.isWordTyped("DELET", "DELETE"))
        assertFalse(HistoryDeletionRules.isWordTyped("DELETE ALL", "DELETE"))
        assertFalse(HistoryDeletionRules.isWordTyped("", ""))
    }

    @Test
    fun `done sets go with their drops, planned sets stay, and a day that keeps planned sets is not emptied`() {
        val chains =
            listOf(
                // Monday: a done set with a done drop, a set made done with a drop still planned, a planned set.
                WorkoutSet(id = 1, exerciseId = 1, date = mon, comment = "heavy"),
                WorkoutSet(id = 2, exerciseId = 1, date = mon, setType = SetType.DROP, parentSetId = 1),
                WorkoutSet(id = 3, exerciseId = 1, date = mon),
                WorkoutSet(
                    id = 4,
                    exerciseId = 1,
                    date = mon,
                    setType = SetType.DROP,
                    parentSetId = 3,
                    isPlanned = true,
                ),
                WorkoutSet(id = 5, exerciseId = 1, date = mon, isPlanned = true, comment = "plan"),
                // Tuesday: done only. Wednesday: planned only.
                WorkoutSet(id = 6, exerciseId = 1, date = tue),
                WorkoutSet(id = 7, exerciseId = 1, date = wed, isPlanned = true),
            )
        val coverage = HistoryCoverage.of(HistoryScope.All)

        assertEquals(listOf(1L, 2L, 3L, 4L, 6L), coverage.deletedSets(chains).map { it.id })
        // Three done chains; only Tuesday is left without any set.
        assertEquals(
            HistoryCounts(sets = 3, setsWithComments = 1, emptiedDays = 1, workoutComments = 0),
            coverage.counts(chains, emptyList()),
        )
        // Only planned sets: nothing to delete.
        val plannedOnly = HistoryCoverage.of(HistoryScope.DateRange(wed, wed))
        assertEquals(emptyList<WorkoutSet>(), plannedOnly.deletedSets(chains))
        assertTrue(plannedOnly.counts(chains, emptyList()).isEmpty)
    }
}
