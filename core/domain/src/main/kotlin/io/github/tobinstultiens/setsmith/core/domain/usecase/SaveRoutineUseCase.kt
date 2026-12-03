package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineRules
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineNameTakenException
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** The outcome of [SaveRoutineUseCase]. */
sealed interface SaveRoutineResult {
    /** Stored; [id] is the routine's id (the new one for a new routine). */
    data class Saved(
        val id: Long,
    ) : SaveRoutineResult

    /** Nothing stored: the name is not accepted. */
    data class InvalidName(
        val error: RoutineNameError,
    ) : SaveRoutineResult

    /** Nothing stored: the routine being changed no longer exists. */
    data object NotFound : SaveRoutineResult
}

/**
 * Creates a routine ([NEW_ROUTINE]) or changes the name and notes of one, applying [RoutineRules]: both are stored
 * trimmed; the name must not be empty and must not be another routine's name ignoring case. The repository checks
 * the name again in the transaction that writes, so a name taken at the same moment is reported as
 * [RoutineNameError.TAKEN] rather than stored twice.
 */
class SaveRoutineUseCase
    @Inject
    constructor(
        private val routines: RoutineRepository,
    ) {
        suspend operator fun invoke(
            routineId: Long,
            name: String,
            notes: String,
        ): SaveRoutineResult {
            val all = routines.observeRoutines().first().map { it.routine }
            val error = RoutineRules.nameError(name, routineId, all)
            val routine =
                Routine(
                    id = routineId,
                    name = RoutineRules.normalizedName(name),
                    notes = RoutineRules.normalizedNotes(notes),
                )
            return when {
                routineId != NEW_ROUTINE && all.none { it.id == routineId } -> SaveRoutineResult.NotFound
                error != null -> SaveRoutineResult.InvalidName(error)
                else -> store(routine)
            }
        }

        private suspend fun store(routine: Routine): SaveRoutineResult =
            try {
                when {
                    routine.id == NEW_ROUTINE -> SaveRoutineResult.Saved(routines.addRoutine(routine))
                    routines.updateRoutine(routine) -> SaveRoutineResult.Saved(routine.id)
                    else -> SaveRoutineResult.NotFound
                }
            } catch (_: RoutineNameTakenException) {
                SaveRoutineResult.InvalidName(RoutineNameError.TAKEN)
            }

        companion object {
            /** The id passed to create a routine instead of changing one. */
            const val NEW_ROUTINE = 0L
        }
    }
