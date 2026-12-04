package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The record history against the fixture dataset (hand-worked in the comments) and on small sets of its own. */
class RecordHistoryTest {
    private val day = LocalDate.of(2026, 3, 1)

    private fun set(
        id: Long,
        weight: Double,
        reps: Int,
        date: LocalDate = day,
        order: Int = 1,
    ) = WorkoutSet(id = id, exerciseId = 1, date = date, order = order, weightKg = weight, reps = reps)

    private fun ids(
        sets: List<WorkoutSet>,
        reps: Int,
        type: ExerciseType = ExerciseType.WEIGHT_AND_REPS,
    ) = RecordHistory.of(type, sets, reps).map { it.id }

    private fun bench(reps: Int) = ids(FixtureDataset.benchSets, reps)

    @Test
    fun `several records over time are listed newest first`() {
        // 4 reps: 85 on 09-21 (12), then 90 on 10-05 (13).
        assertEquals(listOf(13L, 12L), bench(4))
        // 3 reps: 80 on 08-10 (4), then 90 on 08-24 (8): faded by 90 x 4 for the records screen, but still history.
        assertEquals(listOf(8L, 4L), bench(3))
    }

    @Test
    fun `an equal weight is not a new record, the earlier set stays`() {
        // 8 reps: 60 (1), 60 again (2, tie), 62.5 on 08-17 (6), then lighter 60 (29) and 55 (30).
        assertEquals(listOf(6L, 1L), bench(8))
        // 5 reps: 70 (3), 70 again (5, tie), 65 and 65 (31, 32), then 72.5 on 09-14 (11).
        assertEquals(listOf(11L, 3L), bench(5))
        // 1 rep: 85 (7) and 85 again three months later (17).
        assertEquals(listOf(7L), bench(1))
        // 16 reps: 70 (19) and 70 a week later (20).
        assertEquals(listOf(19L), bench(16))
    }

    @Test
    fun `two equal sets on one day give one record, the first of them`() {
        assertEquals(listOf(9L), bench(10))
    }

    @Test
    fun `two sets on one day that both beat the history are both records`() {
        // Squat 5 reps: 83.9 (21) then 93.0 (22) on 08-04, then 102.1 (23) and a tie (24) a week later.
        assertEquals(listOf(23L, 22L, 21L), ids(FixtureDataset.squatSets, 5))
    }

    @Test
    fun `a rep count with a single set has that set as its history`() {
        assertEquals(listOf(18L), bench(9))
        assertEquals(listOf(15L), bench(20))
    }

    @Test
    fun `a rep count nobody lifted, and a bodyweight rep count, have no history`() {
        assertTrue(bench(2).isEmpty())
        // 0 x 12 (14) has no weight: it takes part in no record.
        assertTrue(bench(12).isEmpty())
        assertTrue(bench(0).isEmpty())
        assertTrue(bench(-1).isEmpty())
    }

    @Test
    fun `the answer does not depend on the order the sets are given in`() {
        val shuffled = FixtureDataset.benchSets.shuffled(java.util.Random(7))

        assertEquals(bench(5), ids(shuffled, 5))
        assertEquals(bench(8), ids(shuffled, 8))
    }

    @Test
    fun `sets logged out of date order are judged in the order of their dates`() {
        // The set of the 3rd was typed in last: it was still the first lift, and the 2nd's 100 beat it.
        val sets =
            listOf(
                set(1, 100.0, 5, date = day.plusDays(1)),
                set(2, 90.0, 5, date = day),
                set(3, 95.0, 5, date = day.plusDays(2)),
            )

        // 90 first, 100 beats it, 95 two days on is no record.
        assertEquals(listOf(1L, 2L), ids(sets, 5))
    }

    @Test
    fun `within a day the position decides what came first, then the id`() {
        val sets = listOf(set(1, 100.0, 5, order = 2), set(2, 90.0, 5, order = 1), set(3, 100.0, 5, order = 2))

        // 90 (position 1) first, then 100 (position 2, the lower id): the second 100 is a tie.
        assertEquals(listOf(1L, 2L), ids(sets, 5))
        // A lighter set after a heavier one on the same day is not a record.
        assertEquals(listOf(2L), ids(listOf(set(1, 90.0, 5, order = 2), set(2, 100.0, 5, order = 1)), 5))
    }

    @Test
    fun `weights that are the same at the stored four decimals are equal`() {
        val sets = listOf(set(1, 100.00004, 5), set(2, 100.00001, 5, date = day.plusDays(1)))

        assertEquals(listOf(1L), ids(sets, 5))
    }

    @Test
    fun `a lighter set after a heavier one is not a record however far apart`() {
        val sets = listOf(set(1, 100.0, 5), set(2, 99.0, 5, date = day.plusDays(400)))

        assertEquals(listOf(1L), ids(sets, 5))
    }

    @Test
    fun `no sets and a single set`() {
        assertTrue(ids(emptyList(), 5).isEmpty())
        assertEquals(listOf(1L), ids(listOf(set(1, 60.0, 5)), 5))
    }

    @Test
    fun `only weight and reps exercises have a history`() {
        val sets = listOf(set(1, 60.0, 5))

        ExerciseType.entries.filter { it != ExerciseType.WEIGHT_AND_REPS }.forEach {
            assertTrue(it.name, ids(sets, 5, it).isEmpty())
        }
    }

    @Test
    fun `the newest entry of a rep count is the actual record of the records screen when nothing beat it`() {
        // The records screen's actual record of each rep count is the heaviest set (the earliest of ties), which is
        // the oldest entry with the highest weight: the first entry of the history, newest first.
        PersonalRecords.actualRecords(FixtureDataset.benchSets).forEach { record ->
            assertEquals("${record.reps} reps", record.set.id, bench(record.reps).first())
        }
    }
}
