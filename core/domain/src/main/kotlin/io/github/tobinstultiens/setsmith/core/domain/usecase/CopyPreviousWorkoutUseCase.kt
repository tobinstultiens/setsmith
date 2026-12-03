package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTransfer
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTransferRepository
import java.time.LocalDate
import javax.inject.Inject

/**
 * "Copy previous workout" (LOG-08): copies every set of the latest workout before the target day
 * ([WorkoutTransfer.previousWorkoutDate]) to it in one step, by the rules of "Copy workout" with everything ticked and
 * unchanged, and rebuilds the record marks of the exercises copied to in the same transaction. The result names the
 * day that was copied.
 */
class CopyPreviousWorkoutUseCase
    @Inject
    constructor(
        private val transfers: WorkoutTransferRepository,
    ) {
        private val rule = RecordRule(PersonalRecords::recordSetIds)

        suspend operator fun invoke(target: LocalDate): WorkoutCopyResult = transfers.copyPreviousWorkout(target, rule)
    }
