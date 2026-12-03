package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordMarkRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import javax.inject.Inject

/**
 * Rebuilds the personal record marks from the sets, with the one rule of [PersonalRecords.recordSetIds]. Every
 * path that changes the sets of an exercise ends here, so a mark is never left behind; the marks are kept
 * whether or not the user shows trophies.
 */
class RebuildPersonalRecordsUseCase
    @Inject
    constructor(
        private val marks: RecordMarkRepository,
    ) {
        private val rule = RecordRule(PersonalRecords::recordSetIds)

        /** Rebuilds the marks of the exercise [exerciseId] in one transaction. */
        suspend operator fun invoke(exerciseId: Long) = marks.rebuildMarks(exerciseId, rule)

        /** Rebuilds the marks of every exercise in one transaction ("Recalculate personal records"). */
        suspend fun forAllExercises(): Int = marks.rebuildAllMarks(rule)

        /**
         * Makes the marks right once without the user asking: on the first start of an app version whose rule has
         * not built the marks of this database yet (an upgrade, a restored old backup). Cheap when they are current.
         */
        suspend fun ifStale(): Boolean = marks.rebuildAllMarksIfStale(rule)
    }
