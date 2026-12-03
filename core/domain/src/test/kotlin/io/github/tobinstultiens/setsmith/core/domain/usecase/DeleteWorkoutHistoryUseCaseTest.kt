package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeHistoryDeletionRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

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

    private fun time(
        date: LocalDate,
        running: Boolean = false,
    ): WorkoutTime {
        val start = TimePoint(date.atTime(18, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
        return WorkoutTime(date, start, if (running) null else start.copy(instant = start.instant.plusSeconds(3600)))
    }

    @Test
    fun `a range deletes the workout times of its days, running or not, also of days without sets`() =
        runTest {
            val wed = tue.plusDays(1)
            listOf(time(mon), time(tue, running = true), time(wed), time(wed.plusDays(1))).forEach {
                workouts.workoutTimes.value += it.date to it
            }
            val scope = HistoryScope.DateRange(tue, wed)
            val shown = deletions.observeCounts(scope).first()

            assertEquals(HistoryCounts(1, 0, 1, 0, workoutTimes = 2), shown)
            assertEquals(HistoryDeletion.Deleted(shown), delete(scope, shown))
            assertEquals(
                listOf(mon, wed.plusDays(1)),
                workouts.workoutTimes.value.keys
                    .sorted(),
            )
        }

    @Test
    fun `all history deletes every workout time, one exercise's history none`() =
        runTest {
            workouts.workoutTimes.value += mon to time(mon)

            val oneExercise = HistoryScope.OneExercise(2)
            delete(oneExercise, deletions.observeCounts(oneExercise).first())
            assertEquals(
                "its day left without sets keeps its time",
                listOf(mon),
                workouts.workoutTimes.value.keys
                    .toList(),
            )

            val all = deletions.observeCounts(HistoryScope.All).first()
            assertEquals(1, all.workoutTimes)
            delete(HistoryScope.All, all)
            assertTrue(workouts.workoutTimes.value.isEmpty())
        }

    @Test
    fun `a time started since the counts were shown deletes nothing`() =
        runTest {
            val scope = HistoryScope.DateRange(tue, tue)
            val shown = deletions.observeCounts(scope).first()
            workouts.workoutTimes.value += tue to time(tue, running = true)

            assertEquals(HistoryDeletion.Changed(shown.copy(workoutTimes = 1)), delete(scope, shown))
            assertEquals(3, workouts.allSets.size)
        }
}
