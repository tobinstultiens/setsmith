package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutRemoval
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseRemoval
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject

/**
 * Deletes exercises from one day's workout (LOG-07): only that day's sets of those exercises, with their comments
 * ([WorkoutRemoval]). The user confirms what [removal] counted; the delete counts again in its transaction and
 * removes nothing when that changed meanwhile. After a delete the personal record marks of every exercise that
 * lost sets are rebuilt, so a record deleted with its day hands the trophy to the next best set of other days.
 */
class DeleteExercisesFromWorkoutUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
        private val rebuildRecords: RebuildPersonalRecordsUseCase,
    ) {
        /** What deleting [exerciseIds] from the workout of [date] would remove now. */
        suspend fun removal(
            date: LocalDate,
            exerciseIds: Collection<Long>,
        ): WorkoutExerciseRemoval = WorkoutRemoval.of(workouts.observeSetsOn(date).first(), exerciseIds)

        /** Deletes the sets of [exerciseIds] on [date] if what that removes is still [confirmed]. */
        suspend operator fun invoke(
            date: LocalDate,
            exerciseIds: Collection<Long>,
            confirmed: WorkoutExerciseRemoval,
        ): WorkoutExerciseDeletion {
            val ids = exerciseIds.distinct()
            val result = workouts.deleteExercisesOn(date, ids, confirmed)
            if (result is WorkoutExerciseDeletion.Deleted) ids.forEach { rebuildRecords(it) }
            return result
        }
    }
