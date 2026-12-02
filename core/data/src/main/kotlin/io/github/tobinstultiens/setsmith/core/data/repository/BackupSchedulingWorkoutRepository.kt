package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import java.time.LocalDate

/**
 * The [WorkoutRepository] the app gets: [workouts], plus a reschedule of the automatic backup (DAT-02) after every
 * change to the logged workouts, so the backup runs about an hour after the last set of a workout. Each change
 * pushes the backup back, so one workout ends in one backup.
 *
 * It wraps the repository where it is bound instead of being called from the use cases, so every way a set is
 * logged, edited or deleted counts, now and later. Reads (`get...`, `observe...`) pass through unchanged; a test
 * fails if a new write of [WorkoutRepository] is not overridden here. Scheduling never makes a change
 * fail: the change is stored first, and a scheduling error is only logged.
 */
internal class BackupSchedulingWorkoutRepository(
    private val workouts: WorkoutRepository,
    private val scheduler: AutomaticBackupScheduler,
) : WorkoutRepository by workouts {
    override suspend fun addSet(set: WorkoutSet): WorkoutSet = workouts.addSet(set).also { changed() }

    override suspend fun updateSet(set: WorkoutSet) {
        workouts.updateSet(set)
        changed()
    }

    override suspend fun updateSetComment(
        id: Long,
        comment: String?,
    ) {
        workouts.updateSetComment(id, comment)
        changed()
    }

    override suspend fun updateSetCompleted(
        id: Long,
        isCompleted: Boolean,
    ) {
        workouts.updateSetCompleted(id, isCompleted)
        changed()
    }

    override suspend fun deleteSet(id: Long) {
        workouts.deleteSet(id)
        changed()
    }

    override suspend fun saveWorkoutComment(comment: WorkoutComment) {
        workouts.saveWorkoutComment(comment)
        changed()
    }

    override suspend fun deleteWorkoutComment(date: LocalDate) {
        workouts.deleteWorkoutComment(date)
        changed()
    }

    private suspend fun changed() = scheduler.scheduleAfterChangeQuietly()
}
