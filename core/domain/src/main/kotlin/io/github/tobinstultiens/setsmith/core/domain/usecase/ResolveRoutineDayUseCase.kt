package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedPlanRules
import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedSetRules
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedDrops
import io.github.tobinstultiens.setsmith.core.domain.model.ResolvedRoutineExercise
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.PredefinedSetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineExerciseRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject

/**
 * A routine day as it would be logged on [date][invoke] (RTN-02, for "Log all" of RTN-03): its exercises in the day's
 * order, each with its predefined sets in order and every blank field resolved by [PredefinedSetRules.resolve]
 * against the exercise's most recent workout before [date][invoke] ([PredefinedSetRules.previousWorkout]). An exercise
 * that appears twice in the day is resolved against the same workout both times. A set with a rep range (EFF-01) has
 * its reps resolved like a blank field, falling back to the range's "from". The most recent workout is made of done
 * sets only: a planned set is never "the last workout". Each set comes with what it plans (EFF-04: its range, target
 * effort and planned drops), for the review to carry to the log. Routine exercises whose exercise no longer exists are left
 * out. It only reads; showing and saving the result is the caller's.
 */
class ResolveRoutineDayUseCase
    @Inject
    constructor(
        private val routineExercises: RoutineExerciseRepository,
        private val predefinedSets: PredefinedSetRepository,
        private val exercises: ExerciseRepository,
        private val history: ExerciseHistoryRepository,
    ) {
        suspend operator fun invoke(
            dayId: Long,
            date: LocalDate,
        ): List<ResolvedRoutineExercise> {
            val entries = routineExercises.observeDayExercises(dayId).first()
            val setsByEntry = predefinedSets.observeDayPredefinedSets(dayId).first().groupBy { it.routineExerciseId }
            val byId = exercises.observeExercises().first().associateBy { it.id }
            val previous = mutableMapOf<Long, List<WorkoutSet>>()
            return entries.mapNotNull { entry ->
                val exercise = byId[entry.exerciseId] ?: return@mapNotNull null
                val lastWorkout =
                    previous.getOrPut(exercise.id) {
                        val page = history.getHistoryPage(exercise.id, before = date, limit = 1)
                        PredefinedSetRules.previousWorkout(page.flatMap { it.sets }, date)
                    }
                val planned = setsByEntry[entry.id].orEmpty().sortedWith(compareBy({ it.position }, { it.id }))
                ResolvedRoutineExercise(
                    routineExercise = entry,
                    exercise = exercise,
                    sets =
                        PredefinedSetRules.resolve(
                            planned.map { it.values },
                            lastWorkout,
                            exercise.type,
                            planned.map { it.plan },
                        ),
                    plans = planned.map { PredefinedPlanRules.planOf(it, exercise.type) },
                    drops = planned.map { if (exercise.type.hasWeight) it.plan.drops else PlannedDrops.None },
                )
            }
        }
    }
