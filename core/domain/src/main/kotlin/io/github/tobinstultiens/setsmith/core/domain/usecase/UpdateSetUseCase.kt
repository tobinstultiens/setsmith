package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.SetValidation
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import javax.inject.Inject

/** What an update does to a set's effort (EFF-01). */
sealed interface EffortEdit {
    /** The set keeps the effort it has. */
    data object Keep : EffortEdit

    /** The set gets [effort]; null clears it. */
    data class To(
        val effort: Effort?,
    ) : EffortEdit
}

/**
 * Replaces the values of a stored set, if the new values are valid, and rebuilds the personal record marks of the
 * exercise; only the values are written, so its exercise, places, comment and other fields stay as stored even when
 * another write (a reorder or replace, LOG-07) changed them after the set was read here. The set's effort (EFF-01) is
 * written only when [EffortEdit.To] asks for it; by default it stays as stored.
 */
class UpdateSetUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
        private val rebuildRecords: RebuildPersonalRecordsUseCase,
    ) {
        suspend operator fun invoke(
            exercise: Exercise,
            setId: Long,
            values: SetValues,
            effort: EffortEdit = EffortEdit.Keep,
        ): SaveSetResult {
            val existing = workouts.getSet(setId) ?: return SaveSetResult.NotFound
            val stored = values.forType(exercise.type)
            val updated =
                existing.copy(
                    weightKg = stored.weightKg,
                    reps = stored.reps,
                    distanceMetres = stored.distanceMetres,
                    distanceUnit = stored.distanceUnit,
                    durationSeconds = stored.durationSeconds,
                )
            val error = SetValidation.validate(exercise.type, updated)
            return if (error != null) SaveSetResult.Invalid(error) else save(exercise, existing, updated, effort)
        }

        private suspend fun save(
            exercise: Exercise,
            existing: WorkoutSet,
            updated: WorkoutSet,
            effort: EffortEdit,
        ): SaveSetResult {
            if (effort is EffortEdit.To) workouts.updateSetEffort(updated.id, effort.effort)
            workouts.updateSetValues(updated)
            rebuildRecords(exercise.id)
            val marked = workouts.getSet(updated.id) ?: updated
            return SaveSetResult.Saved(marked, isNewRecord = marked.isPersonalRecord && !existing.isPersonalRecord)
        }
    }
