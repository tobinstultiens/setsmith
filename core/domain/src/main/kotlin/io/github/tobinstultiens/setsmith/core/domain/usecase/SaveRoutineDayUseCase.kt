package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineRules
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineDayRepository
import javax.inject.Inject

/** The outcome of [SaveRoutineDayUseCase]. */
sealed interface SaveRoutineDayResult {
    /** Stored; [id] is the day's id (the new one for a new day). */
    data class Saved(
        val id: Long,
    ) : SaveRoutineDayResult

    /** Nothing stored: the name is empty after trimming. */
    data object EmptyName : SaveRoutineDayResult

    /** Nothing stored: the routine (for a new day) or the day (for a rename) no longer exists. */
    data object NotFound : SaveRoutineDayResult
}

/**
 * Adds a day ([NEW_DAY]) at the end of a routine or renames one, applying [RoutineRules]: the name is stored trimmed
 * and must not be empty. It does not have to be unique within the routine.
 */
class SaveRoutineDayUseCase
    @Inject
    constructor(
        private val days: RoutineDayRepository,
    ) {
        suspend operator fun invoke(
            routineId: Long,
            dayId: Long,
            name: String,
        ): SaveRoutineDayResult {
            if (!RoutineRules.isDayNameValid(name)) return SaveRoutineDayResult.EmptyName
            val stored = RoutineRules.normalizedDayName(name)
            return if (dayId == NEW_DAY) {
                days.addDay(routineId, stored)?.let(SaveRoutineDayResult::Saved) ?: SaveRoutineDayResult.NotFound
            } else if (days.renameDay(dayId, stored)) {
                SaveRoutineDayResult.Saved(dayId)
            } else {
                SaveRoutineDayResult.NotFound
            }
        }

        companion object {
            /** The id passed to add a day instead of renaming one. */
            const val NEW_DAY = 0L
        }
    }
