package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineLogRules
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject

/**
 * How many of the exercises of the routine day [dayId] the workout of [date] already has
 * ([RoutineLogRules.alreadyLogged]): the number the warning before "Log all" names; zero means the review opens
 * without a question. Used by the routine screen and by the exercise picker's routine view.
 */
class CountLoggedRoutineExercisesUseCase
    @Inject
    constructor(
        private val dayExercises: RoutineExerciseRepository,
        private val workouts: WorkoutRepository,
    ) {
        suspend operator fun invoke(
            dayId: Long,
            date: LocalDate,
        ): Int {
            val exerciseIds = dayExercises.observeDayExercises(dayId).first().map { it.exerciseId }
            return RoutineLogRules.alreadyLogged(exerciseIds, workouts.observeSetsOn(date).first())
        }
    }
