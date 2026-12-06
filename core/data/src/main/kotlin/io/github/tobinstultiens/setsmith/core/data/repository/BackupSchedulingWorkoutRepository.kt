package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.calc.DropWeightRule
import io.github.tobinstultiens.setsmith.core.domain.model.EffortEdit
import io.github.tobinstultiens.setsmith.core.domain.model.SetDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.SetDoneResult
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseRemoval
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import java.time.LocalDate

/**
 * The [WorkoutRepository] the app gets: [workouts], plus a reschedule of the automatic backup (DAT-02) after every
 * change to the logged workouts (including reordering, replacing and deleting a day's exercises and sets), so the
 * backup runs about an hour after the last set of a workout. Each change pushes the backup back, so one workout
 * ends in one backup.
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

    override suspend fun updateSetValues(set: WorkoutSet) {
        workouts.updateSetValues(set)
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

    override suspend fun deleteSet(id: Long): SetDeletion = workouts.deleteSet(id).also { changed() }

    override suspend fun addDrop(
        parentId: Long,
        drop: WorkoutSet,
    ): WorkoutSet? = workouts.addDrop(parentId, drop).also { changed() }

    override suspend fun addSetWithDrops(
        set: WorkoutSet,
        drops: List<WorkoutSet>,
    ): WorkoutSet = workouts.addSetWithDrops(set, drops).also { changed() }

    override suspend fun updateSetValuesAndEffort(
        set: WorkoutSet,
        effort: EffortEdit,
    ) {
        workouts.updateSetValuesAndEffort(set, effort)
        changed()
    }

    override suspend fun markSetDone(
        id: Long,
        values: SetValues,
        effort: EffortEdit,
        dropWeight: DropWeightRule,
        records: RecordRule,
    ): SetDoneResult = workouts.markSetDone(id, values, effort, dropWeight, records).also { changed() }

    override suspend fun deletePlannedSets(date: LocalDate): Int = workouts.deletePlannedSets(date).also { changed() }

    override suspend fun saveWorkoutComment(comment: WorkoutComment) {
        workouts.saveWorkoutComment(comment)
        changed()
    }

    override suspend fun deleteWorkoutComment(date: LocalDate) {
        workouts.deleteWorkoutComment(date)
        changed()
    }

    override suspend fun reorderSets(
        date: LocalDate,
        exerciseId: Long,
        setIds: List<Long>,
    ) {
        workouts.reorderSets(date, exerciseId, setIds)
        changed()
    }

    override suspend fun reorderExercises(
        date: LocalDate,
        exerciseIds: List<Long>,
    ) {
        workouts.reorderExercises(date, exerciseIds)
        changed()
    }

    override suspend fun moveSetsToExercise(
        date: LocalDate,
        fromExerciseId: Long,
        toExerciseId: Long,
    ): Int = workouts.moveSetsToExercise(date, fromExerciseId, toExerciseId).also { changed() }

    override suspend fun deleteExercisesOn(
        date: LocalDate,
        exerciseIds: List<Long>,
        confirmed: WorkoutExerciseRemoval,
    ): WorkoutExerciseDeletion = workouts.deleteExercisesOn(date, exerciseIds, confirmed).also { changed() }

    private suspend fun changed() = scheduler.scheduleAfterChangeQuietly()
}
