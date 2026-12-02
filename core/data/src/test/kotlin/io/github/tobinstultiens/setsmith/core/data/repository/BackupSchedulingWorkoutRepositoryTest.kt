package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.domain.backup.FakeAutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Logging, editing or deleting sets and comments reschedules the automatic backup (DAT-02); reading does not. */
@RunWith(AndroidJUnit4::class)
class BackupSchedulingWorkoutRepositoryTest {
    private val day = LocalDate.parse("2026-12-02")
    private val stored = FakeWorkoutRepository()
    private val scheduler = FakeAutomaticBackupScheduler()
    private val workouts = BackupSchedulingWorkoutRepository(stored, scheduler)

    private fun set() = WorkoutSet(id = 0, exerciseId = 1, date = day, order = 0, weightKg = 100.0, reps = 5)

    @Test
    fun `every logged set pushes the backup back`() =
        runTest {
            workouts.addSet(set())
            assertEquals(1, scheduler.scheduled)
            workouts.addSet(set())
            assertEquals(2, scheduler.scheduled)
            assertEquals(2, stored.observeSetsOn(day).first().size)
        }

    @Test
    fun `editing and deleting sets and comments also push it back`() =
        runTest {
            val logged = workouts.addSet(set())
            workouts.updateSet(logged.copy(reps = 6))
            workouts.deleteSet(logged.id)
            workouts.saveWorkoutComment(WorkoutComment(day, "Good session"))
            workouts.deleteWorkoutComment(day)
            assertEquals(5, scheduler.scheduled)
        }

    @Test
    fun `reading does not schedule anything`() =
        runTest {
            stored.addSet(set())
            workouts.observeSetsOn(day).first()
            workouts.getWorkoutDates()
            workouts.getSet(1)
            assertEquals(0, scheduler.scheduled)
        }

    @Test
    fun `a set is stored even when scheduling fails`() =
        runTest {
            scheduler.failure = IllegalStateException("WorkManager is not available")
            val logged = workouts.addSet(set())
            assertEquals(listOf(logged), stored.observeSetsOn(day).first())
        }
}
