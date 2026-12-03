package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeHistoryDeletionRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DeleteWorkoutHistoryUseCaseTest {
    private val mon = LocalDate.of(2026, 11, 30)
    private val tue = mon.plusDays(1)

    private val workouts =
        FakeWorkoutRepository(
            initialSets =
                listOf(
                    WorkoutSet(id = 1, exerciseId = 1, date = mon, weightKg = 100.0, reps = 5, isPersonalRecord = true),
                    WorkoutSet(id = 2, exerciseId = 1, date = tue, weightKg = 90.0, reps = 5),
                    WorkoutSet(id = 3, exerciseId = 2, date = mon, weightKg = 60.0, reps = 5, isPersonalRecord = true),
                ),
            initialComments = listOf(WorkoutComment(mon, "short")),
        )
    private val deletions = FakeHistoryDeletionRepository(workouts)
    private val delete = DeleteWorkoutHistoryUseCase(deletions)

    @Test
    fun `a confirmed range is deleted and the next best set takes the record`() =
        runTest {
            val scope = HistoryScope.DateRange(mon, mon)
            val shown = deletions.observeCounts(scope).first()

            val result = delete(scope, shown)

            assertEquals(HistoryDeletion.Deleted(HistoryCounts(2, 0, 1, 1)), result)
            assertEquals(listOf(2L), workouts.allSets.map { it.id })
            assertTrue(workouts.allSets.single().isPersonalRecord)
            assertTrue(workouts.allComments.isEmpty())
        }

    @Test
    fun `counts that changed since they were shown delete nothing and return the new counts`() =
        runTest {
            val scope = HistoryScope.OneExercise(1)
            val shown = deletions.observeCounts(scope).first()
            deletions.beforeDelete =
                { workouts.addSet(WorkoutSet(exerciseId = 1, date = tue, weightKg = 95.0, reps = 5)) }

            val result = delete(scope, shown)

            assertEquals(HistoryDeletion.Changed(shown.copy(sets = 3)), result)
            assertEquals(4, workouts.allSets.size)
        }

    @Test
    fun `nothing confirmed deletes nothing`() =
        runTest {
            val result = delete(HistoryScope.OneExercise(42), HistoryCounts.None)

            assertEquals(HistoryDeletion.Changed(HistoryCounts.None), result)
            assertTrue(deletions.requests.isEmpty())
            assertEquals(3, workouts.allSets.size)
        }
}
