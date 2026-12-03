package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Reads of the logged sets over a range of dates, for the calendar. They are kept apart from [WorkoutRepository]
 * (which is already large, and whose writes schedule the automatic backup); the calendar joins exercises and
 * categories itself from their repositories.
 */
interface WorkoutRangeRepository {
    /**
     * The sets logged from [from] to [to], both included, ordered by date and then in workout order within each
     * date (`WorkoutOrder`); empty if [from] is after [to]. Emits again whenever they change.
     */
    fun observeSetsBetween(
        from: LocalDate,
        to: LocalDate,
    ): Flow<List<WorkoutSet>>
}
