package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.SetValidation
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import javax.inject.Inject

/** Replaces the values of a stored set, if the new values are valid; its position, comment and other fields stay. */
class UpdateSetUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
    ) {
        suspend operator fun invoke(
            exercise: Exercise,
            setId: Long,
            values: SetValues,
        ): SaveSetResult {
            val existing = workouts.getSet(setId) ?: return SaveSetResult.NotFound
            val updated = existing.copy(weightKg = values.weightKg, reps = values.reps)
            val error = SetValidation.validate(exercise.type, updated)
            if (error == null) workouts.updateSet(updated)
            return if (error == null) SaveSetResult.Saved(updated) else SaveSetResult.Invalid(error)
        }
    }
