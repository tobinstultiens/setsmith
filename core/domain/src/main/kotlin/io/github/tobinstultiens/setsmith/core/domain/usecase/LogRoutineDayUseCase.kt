package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedPlanRules
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineLogRules
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineSupersetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTransfer
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewExercise
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogRequest
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogResult
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogSet
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSuperset
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.PredefinedSetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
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
 * rest timer: it does not go through [SaveSetUseCase]. Each set keeps what its predefined set planned (EFF-01: rep
 * range and target effort, [PredefinedPlanRules.planOf]), copied now so later changes to the routine leave it alone;
 * the sets are done sets, as before planned sets existed.
 */
class LogRoutineDayUseCase
    @Inject
    constructor(
        private val transfers: WorkoutTransferRepository,
        private val exercises: ExerciseRepository,
        private val predefinedSets: PredefinedSetRepository,
    ) {
        suspend operator fun invoke(
            date: LocalDate,
            review: List<LogReviewExercise>,
            supersets: List<RoutineSuperset>,
        ): RoutineLogResult =
            logRoutineDay(transfers, exercises, date, review, supersets) { present, typeOf ->
                val planned = predefinedSetsOf(predefinedSets, present)
                RoutineLogRules.toLogWithPlans(present, typeOf) { planned[it].orEmpty() }
            }
    }

/**
 * "Log all" of a routine day as planned sets (EFF-01; called by nothing until EFF-06 switches the routine log to it):
 * exactly [LogRoutineDayUseCase], with the same review, checks, landing, supersets and record marks, but every set is
 * written planned, and every drop percentage its predefined set plans becomes a planned drop under it with its weight
 * by the drop weight rule ([RoutineLogRules.toPlanned]). Planned sets count nowhere until they are done
 * ([MarkPlannedSetDoneUseCase]).
 */
class LogPlannedRoutineDayUseCase
    @Inject
    constructor(
        private val transfers: WorkoutTransferRepository,
        private val exercises: ExerciseRepository,
        private val predefinedSets: PredefinedSetRepository,
        private val settings: SettingsRepository,
    ) {
        suspend operator fun invoke(
            date: LocalDate,
            review: List<LogReviewExercise>,
            supersets: List<RoutineSuperset>,
        ): RoutineLogResult =
            logRoutineDay(transfers, exercises, date, review, supersets) { present, typeOf ->
                val planned = predefinedSetsOf(predefinedSets, present)
                val byId = exercises.observeExercises().first().associateBy { it.id }
                val rules =
                    present.map { it.exerciseId }.distinct().associateWith {
                        settings.dropWeightRule(
                            byId.getValue(it),
                        )
                    }
                RoutineLogRules.toPlanned(present, typeOf, { planned[it].orEmpty() }, rules::getValue)
            }
    }

private val routineLogRule = RecordRule(PersonalRecords::recordSetIds)

/** The predefined sets of every routine exercise of [review], each in order, read now (the plan is copied at log time). */
private suspend fun predefinedSetsOf(
    predefinedSets: PredefinedSetRepository,
    review: List<LogReviewExercise>,
): Map<Long, List<PredefinedSet>> =
    review.map { it.routineExerciseId }.distinct().associateWith { id ->
        predefinedSets.observePredefinedSets(id).first().sortedWith(compareBy({ it.position }, { it.id }))
    }

/** The flow both "Log all" use cases share; [toSets] makes the sets to store from the exercises that still exist. */
private suspend fun logRoutineDay(
    transfers: WorkoutTransferRepository,
    exercises: ExerciseRepository,
    date: LocalDate,
    review: List<LogReviewExercise>,
    supersets: List<RoutineSuperset>,
    toSets: suspend (List<LogReviewExercise>, (Long) -> ExerciseType?) -> List<RoutineLogSet>,
): RoutineLogResult {
    val types = exercises.observeExercises().first().associate { it.id to it.type }
    val present = review.filter { it.exerciseId in types }
    return when {
        RoutineLogRules.missing(present, types::get).isNotEmpty() -> {
            RoutineLogResult.MissingValues
        }

        RoutineLogRules.toLog(present, types::get).isEmpty() -> {
            RoutineLogResult.NothingToLog
        }

        else -> {
            val sets = toSets(present, types::get)
            val logged = RoutineLogRules.loggedExercises(present)
            val carried =
                RoutineSupersetRules.forLog(
                    supersets,
                    logged,
                    review.map { it.routineExerciseId },
                    date,
                )
            transfers.logRoutineDay(RoutineLogRequest(date, sets, carried), routineLogRule)
        }
    }
}
