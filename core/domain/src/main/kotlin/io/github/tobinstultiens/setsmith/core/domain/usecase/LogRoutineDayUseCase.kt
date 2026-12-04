package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineLogRules
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineSupersetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTransfer
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewExercise
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogRequest
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogResult
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSuperset
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTransferRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject

/**
 * "Log all" of a routine day (RTN-03): adds the ticked sets of the [review][invoke] to [date][invoke] after the day's
 * exercises, in the routine's order and not completed, and recreates the routine day's [supersets][invoke] whose
 * members get sets ([RoutineSupersetRules.forLog]), in one transaction that also rebuilds the record marks of the
 * exercises it adds to ([WorkoutTransferRepository.logRoutineDay], the copy machinery of "Copy workout": an exercise
 * the day already has keeps its place and gets the sets after its own, [WorkoutTransfer.logged]).
 *
 * Nothing is written while a ticked set lacks a value ([RoutineLogRules.isMissing], the Track tab's rule).
 * Exercises deleted since the review opened are left out. Like a copy, logging never starts the workout timer or the
 * rest timer: it does not go through [SaveSetUseCase].
 */
class LogRoutineDayUseCase
    @Inject
    constructor(
        private val transfers: WorkoutTransferRepository,
        private val exercises: ExerciseRepository,
    ) {
        private val rule = RecordRule(PersonalRecords::recordSetIds)

        suspend operator fun invoke(
            date: LocalDate,
            review: List<LogReviewExercise>,
            supersets: List<RoutineSuperset>,
        ): RoutineLogResult {
            val types = exercises.observeExercises().first().associate { it.id to it.type }
            val present = review.filter { it.exerciseId in types }
            val sets = RoutineLogRules.toLog(present, types::get)
            return when {
                RoutineLogRules.missing(present, types::get).isNotEmpty() -> {
                    RoutineLogResult.MissingValues
                }

                sets.isEmpty() -> {
                    RoutineLogResult.NothingToLog
                }

                else -> {
                    val logged = RoutineLogRules.loggedExercises(present)
                    val carried =
                        RoutineSupersetRules.forLog(
                            supersets,
                            logged,
                            review.map { it.routineExerciseId },
                            date,
                        )
                    transfers.logRoutineDay(RoutineLogRequest(date, sets, carried), rule)
                }
            }
        }
    }
