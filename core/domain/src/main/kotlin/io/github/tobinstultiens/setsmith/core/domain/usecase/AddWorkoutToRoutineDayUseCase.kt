package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedSetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineRules
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineSupersetRules
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.SupersetRepository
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
 * removes what they do not want. Since RTN-02 each added exercise brings its logged sets of that day as predefined
 * sets with fixed values, in order ([PredefinedSetRules.fromWorkout]); comments, ticks and record marks stay behind.
 * Since RTN-03 the workout's supersets come along as routine supersets when two or more of their exercises are added
 * ([RoutineSupersetRules.fromWorkout]). The exercises, their sets and the supersets are written in one transaction.
 */
class AddWorkoutToRoutineDayUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
        private val exercises: ExerciseRepository,
        private val supersets: SupersetRepository,
        private val routineExercises: RoutineExerciseRepository,
    ) {
        suspend operator fun invoke(
            dayId: Long,
            date: LocalDate,
        ): AddWorkoutResult {
            val types = exercises.observeExercises().first().associate { it.id to it.type }
            val planned = PredefinedSetRules.fromWorkout(workouts.observeSetsOn(date).first(), types::get)
            val plannedSupersets = RoutineSupersetRules.fromWorkout(planned, supersets.observeSupersetsOn(date).first())
            return if (routineExercises.addPlannedExercisesToDay(dayId, planned, plannedSupersets)) {
                AddWorkoutResult.Added(planned.size)
            } else {
                AddWorkoutResult.DayNotFound
            }
        }
    }
