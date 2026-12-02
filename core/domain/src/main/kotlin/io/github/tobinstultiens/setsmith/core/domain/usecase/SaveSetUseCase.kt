package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.SetError
import io.github.tobinstultiens.setsmith.core.domain.calc.SetValidation
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import java.time.LocalDate
import javax.inject.Inject

/** What happened when a set was saved or updated. */
sealed interface SaveSetResult {
    /** The set is stored; [set] is it as stored. */
    data class Saved(
        val set: WorkoutSet,
    ) : SaveSetResult

    /** The values are not allowed; nothing was written. */
    data class Invalid(
        val error: SetError,
    ) : SaveSetResult

    /** There is no set to update; nothing was written. */
    data object NotFound : SaveSetResult
}

/**
 * Adds a new set after the exercise's sets of that day, if its values are valid. Values the exercise's type does
 * not record are stored as zero.
 */
class SaveSetUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
    ) {
        suspend operator fun invoke(
            exercise: Exercise,
            date: LocalDate,
            values: SetValues,
        ): SaveSetResult {
            val stored = values.forType(exercise.type)
            val set =
                WorkoutSet(
                    exerciseId = exercise.id,
                    date = date,
                    weightKg = stored.weightKg,
                    reps = stored.reps,
                    distanceMetres = stored.distanceMetres,
                    distanceUnit = stored.distanceUnit,
                    durationSeconds = stored.durationSeconds,
                )
            SetValidation.validate(exercise.type, set)?.let { return SaveSetResult.Invalid(it) }
            return SaveSetResult.Saved(workouts.addSet(set))
        }
    }
