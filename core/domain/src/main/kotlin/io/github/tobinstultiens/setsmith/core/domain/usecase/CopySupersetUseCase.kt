package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.repository.SupersetRepository
import javax.inject.Inject

/**
 * "Copy superset" (LOG-11): adds a superset of an earlier day, with its exercises and their sets of that day, to the
 * selected day, by the copy rules of "Copy workout" (new sets with the values only, not completed, no comments), and
 * makes them a superset there (`SupersetTransfer`). The record marks of the exercises copied to are rebuilt with the
 * one rule of [PersonalRecords.recordSetIds] in the same transaction. A copy onto the superset's own day or a later
 * one is not offered, and is refused here.
 */
class CopySupersetUseCase
    @Inject
    constructor(
        private val supersets: SupersetRepository,
    ) {
        private val rule = RecordRule(PersonalRecords::recordSetIds)

        suspend operator fun invoke(request: SupersetCopyRequest): WorkoutCopyResult =
            if (request.seen.date >= request.target) {
                WorkoutCopyResult.NothingToCopy
            } else {
                supersets.copySuperset(request, rule)
            }
    }
