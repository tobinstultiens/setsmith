package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject

/**
 * The values the input fields start with when the training screen opens for an exercise on a day:
 * with no sets on that day, the first set of the exercise's most recent earlier workout, or empty if there is
 * none; with sets already logged that day, the last of them, as the fields keep the saved values.
 */
class GetInitialSetValuesUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
    ) {
        suspend operator fun invoke(
            exerciseId: Long,
            date: LocalDate,
        ): SetValues {
            val source =
                workouts.observeSetsOn(date, exerciseId).first().lastOrNull()
                    ?: workouts.getFirstSetOfPreviousWorkout(exerciseId, date)
            return source?.let { SetValues(it.weightKg, it.reps) } ?: SetValues.Empty
        }
    }
