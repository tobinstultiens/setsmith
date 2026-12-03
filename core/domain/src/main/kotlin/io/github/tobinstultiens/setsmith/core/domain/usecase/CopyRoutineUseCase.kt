package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.CopyNaming
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineRules
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineNameTakenException
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** The outcome of [CopyRoutineUseCase]. */
sealed interface CopyRoutineResult {
    /** The copy is stored as the routine [id] named [name]. */
    data class Copied(
        val id: Long,
        val name: String,
    ) : CopyRoutineResult

    /** Nothing stored: the routine to copy no longer exists. */
    data object NotFound : CopyRoutineResult

    /** Nothing stored: every name tried was taken at the moment it was written. Copying again starts over. */
    data object NameTaken : CopyRoutineResult
}

/**
 * Copies a routine in full: its notes, its days and their exercises in order, in one transaction. The copy is named
 * with [RoutineRules.copyName] ("Push (copy)", then "Push (copy 2)", ...) against the names stored now. If another
 * write takes that name before the copy is written, the repository refuses it in the transaction and the name is
 * worked out again from the stored names.
 */
class CopyRoutineUseCase
    @Inject
    constructor(
        private val routines: RoutineRepository,
    ) {
        suspend operator fun invoke(
            routineId: Long,
            naming: CopyNaming,
        ): CopyRoutineResult {
            var outcome: CopyRoutineResult? = null
            var attempts = 0
            while (outcome == null && attempts < ATTEMPTS) {
                attempts++
                outcome = attempt(routineId, naming)
            }
            return outcome ?: CopyRoutineResult.NameTaken
        }

        /** One try at copying; null if the name was taken between reading the names and writing. */
        private suspend fun attempt(
            routineId: Long,
            naming: CopyNaming,
        ): CopyRoutineResult? {
            val all = routines.observeRoutines().first().map { it.routine }
            val original = all.firstOrNull { it.id == routineId } ?: return CopyRoutineResult.NotFound
            val name = RoutineRules.copyName(original.name, all.map { it.name }, naming)
            return try {
                routines.copyRoutine(routineId, name)?.let { CopyRoutineResult.Copied(it, name) }
                    ?: CopyRoutineResult.NotFound
            } catch (_: RoutineNameTakenException) {
                null
            }
        }

        private companion object {
            const val ATTEMPTS = 3
        }
    }
