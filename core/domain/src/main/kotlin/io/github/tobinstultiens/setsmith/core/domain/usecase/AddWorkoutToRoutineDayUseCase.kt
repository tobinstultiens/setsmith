package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineRules
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject

/** The outcome of [AddWorkoutToRoutineDayUseCase]. */
sealed interface AddWorkoutResult {
    /** [count] exercises were added at the end of the day (0 when nothing is logged on that date). */
    data class Added(
        val count: Int,
    ) : AddWorkoutResult

    /** Nothing added: the routine day no longer exists. */
    data object DayNotFound : AddWorkoutResult
}

/**
 * "Add from workout" (RTN-01): adds the exercises logged on [date][invoke] to the end of a routine day, in workout
 * order and each once ([RoutineRules.exercisesOfWorkout]). Exercises the day already has are added again; the user
 * removes what they do not want. The logged sets are not brought in (predefined sets are RTN-02).
 */
class AddWorkoutToRoutineDayUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
        private val routineExercises: RoutineExerciseRepository,
    ) {
        suspend operator fun invoke(
            dayId: Long,
            date: LocalDate,
        ): AddWorkoutResult {
            val exerciseIds = RoutineRules.exercisesOfWorkout(workouts.observeSetsOn(date).first())
            return if (routineExercises.addExercisesToDay(dayId, exerciseIds)) {
                AddWorkoutResult.Added(exerciseIds.size)
            } else {
                AddWorkoutResult.DayNotFound
            }
        }
    }
