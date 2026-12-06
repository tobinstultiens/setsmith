package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.model.SetDeletion
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import javax.inject.Inject

/**
 * Deletes a set with its comment and rebuilds the personal record marks of its exercise. A set with drops takes its
 * drops with it (EFF-01); the result says how many, so a screen can name them.
 */
class DeleteSetUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
        private val rebuildRecords: RebuildPersonalRecordsUseCase,
    ) {
        suspend operator fun invoke(setId: Long): SetDeletion {
            val set = workouts.getSet(setId) ?: return SetDeletion.Nothing
            val deletion = workouts.deleteSet(setId)
            rebuildRecords(set.exerciseId)
            return deletion
        }
    }
