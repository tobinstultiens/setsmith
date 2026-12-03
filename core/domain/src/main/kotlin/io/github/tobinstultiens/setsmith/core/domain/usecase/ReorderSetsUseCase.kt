package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import java.time.LocalDate
import javax.inject.Inject

/**
 * Stores a new order of an exercise's sets on one day (LOG-07), renumbered 1, 2, 3, ... ([WorkoutOrder.renumbered]),
 * and rebuilds the exercise's personal record marks: of tied sets the earliest holds the record, and "earliest"
 * within a day is decided by the set order ([PersonalRecords]), so moving one of two tied sets above the other
 * hands the trophy over. Values, comments and ticks stay with their sets.
 */
class ReorderSetsUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
        private val rebuildRecords: RebuildPersonalRecordsUseCase,
    ) {
        suspend operator fun invoke(
            date: LocalDate,
            exerciseId: Long,
            setIds: List<Long>,
        ) {
            workouts.reorderSets(date, exerciseId, setIds)
            rebuildRecords(exerciseId)
        }
    }
