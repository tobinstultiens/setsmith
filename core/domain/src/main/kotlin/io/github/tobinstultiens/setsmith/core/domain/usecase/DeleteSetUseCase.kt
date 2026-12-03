package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import javax.inject.Inject

/** Deletes a set with its comment and rebuilds the personal record marks of its exercise. */
class DeleteSetUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
        private val rebuildRecords: RebuildPersonalRecordsUseCase,
    ) {
        suspend operator fun invoke(setId: Long) {
            val set = workouts.getSet(setId) ?: return
            workouts.deleteSet(setId)
            rebuildRecords(set.exerciseId)
        }
    }
