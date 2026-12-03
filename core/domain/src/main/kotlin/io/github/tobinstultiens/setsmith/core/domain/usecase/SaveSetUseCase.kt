package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.SetError
import io.github.tobinstultiens.setsmith.core.domain.calc.SetValidation
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.SetOrigin
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import java.time.LocalDate
import javax.inject.Inject

/** What happened when a set was saved or updated. */
sealed interface SaveSetResult {
    /**
     * The set is stored; [set] is it as stored, with the personal record mark it has after the marks of its
     * exercise were rebuilt. [isNewRecord] when the set holds a record it did not hold before (a tie does not
     * count): the training screen then tells the user.
     */
    data class Saved(
        val set: WorkoutSet,
        val isNewRecord: Boolean = false,
    ) : SaveSetResult

    /** The values are not allowed; nothing was written. */
    data class Invalid(
        val error: SetError,
    ) : SaveSetResult

    /** There is no set to update; nothing was written. */
    data object NotFound : SaveSetResult
}

/**
 * Adds a new set after the exercise's sets of that day, if its values are valid, and rebuilds the personal record
 * marks of the exercise. Values the exercise's type does not record are stored as zero. The first set of today may
 * then start the workout timer ([AutoStartWorkoutTimerUseCase], LOG-10) when the set comes from the user
 * ([SetOrigin.LOGGED]: the Track tab or a calculator); copied sets never do. [autoStartTimer] is null only where
 * there is no timer (tests of other features).
 */
class SaveSetUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
        private val rebuildRecords: RebuildPersonalRecordsUseCase,
        private val autoStartTimer: AutoStartWorkoutTimerUseCase? = null,
    ) {
        suspend operator fun invoke(
            exercise: Exercise,
            date: LocalDate,
            values: SetValues,
            origin: SetOrigin = SetOrigin.LOGGED,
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
            val added = workouts.addSet(set)
            rebuildRecords(exercise.id)
            val marked = workouts.getSet(added.id) ?: added
            autoStartTimer?.invoke(added, origin)
            return SaveSetResult.Saved(marked, isNewRecord = marked.isPersonalRecord)
        }
    }
