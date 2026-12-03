package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.domain.repository.HistoryDeletionRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import javax.inject.Inject

/**
 * Deletes workout history in bulk (DAT-04) once the user has confirmed the counts they were shown, and recalculates
 * the personal records of what is left: every exercise for all history and for a date range, the one exercise
 * otherwise. The marks are rebuilt with the one rule of [PersonalRecords.recordSetIds], like every other path that
 * changes sets, but inside the delete's own transaction, so there is no moment in which a record set is gone and
 * the next best set not yet marked.
 *
 * Nothing is deleted when [confirmed] is empty: there was nothing to confirm.
 */
class DeleteWorkoutHistoryUseCase
    @Inject
    constructor(
        private val deletions: HistoryDeletionRepository,
    ) {
        private val rule = RecordRule(PersonalRecords::recordSetIds)

        suspend operator fun invoke(
            scope: HistoryScope,
            confirmed: HistoryCounts,
        ): HistoryDeletion =
            if (confirmed.isEmpty) {
                HistoryDeletion.Changed(confirmed)
            } else {
                deletions.deleteIfCountsAre(scope, confirmed, rule)
            }
    }
