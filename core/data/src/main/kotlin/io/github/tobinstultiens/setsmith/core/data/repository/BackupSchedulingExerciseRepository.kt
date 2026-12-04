package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseContents
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdate
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdateResult

/**
 * The [ExerciseRepository] the app gets: [exercises], plus a reschedule of the automatic backup (DAT-02) after
 * every write, as [BackupSchedulingWorkoutRepository] does for sets. Exercise management rewrites logged sets
 * without going through the workout repository (a type change, "keep the numbers", deleting an exercise with its
 * sets, all in one transaction of the exercise DAO), so those changes are scheduled here. Starring an exercise,
 * changing its notes and link from the training screen (EXR-03) and its bar weight from the plate calculator (TLS-03)
 * are writes like the others. Reads (`get...`,
 * `observe...`) pass through unchanged; a test fails if a new write is not overridden here. A write that throws
 * (a taken name) stored nothing and schedules nothing.
 */
internal class BackupSchedulingExerciseRepository(
    private val exercises: ExerciseRepository,
    private val scheduler: AutomaticBackupScheduler,
) : ExerciseRepository by exercises {
    override suspend fun addExercise(exercise: Exercise): Long =
        exercises.addExercise(exercise).also { scheduler.scheduleAfterChangeQuietly() }

    override suspend fun updateExercise(update: ExerciseUpdate): ExerciseUpdateResult =
        exercises.updateExercise(update).also { scheduler.scheduleAfterChangeQuietly() }

    override suspend fun deleteExercise(
        id: Long,
        confirmed: ExerciseContents,
    ): ExerciseDeletion = exercises.deleteExercise(id, confirmed).also { scheduler.scheduleAfterChangeQuietly() }

    override suspend fun setFavourite(
        id: Long,
        isFavourite: Boolean,
    ) = exercises.setFavourite(id, isFavourite).also { scheduler.scheduleAfterChangeQuietly() }

    override suspend fun updateNotes(
        id: Long,
        notes: String,
        link: String,
    ): Boolean = exercises.updateNotes(id, notes, link).also { scheduler.scheduleAfterChangeQuietly() }

    override suspend fun setBarWeight(
        id: Long,
        barWeightKg: Double?,
    ): Boolean = exercises.setBarWeight(id, barWeightKg).also { scheduler.scheduleAfterChangeQuietly() }
}
