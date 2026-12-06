package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.calc.PlannedSets
import io.github.tobinstultiens.setsmith.core.domain.calc.SetValidation
import io.github.tobinstultiens.setsmith.core.domain.di.ApplicationScope
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.EffortEdit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.RestTrigger
import io.github.tobinstultiens.setsmith.core.domain.model.SetDoneResult
import io.github.tobinstultiens.setsmith.core.domain.model.SetOrigin
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * Makes a planned set done (EFF-01; the screen is EFF-06): the set [setId] of [exercise] gets [values] and, with
 * [EffortEdit.To], the effort from the training screen's effort row (a drop's stays none, [Effort.forSet]), and is no
 * longer planned; its drops that are still planned get their weight again from the new weight by the drop weight rule
 * (`PlannedSets.dropWeightsAfterDone`), and the record marks of the exercise are rebuilt, all in one transaction
 * ([WorkoutRepository.markSetDone]). Then, like any saved set, it is handed to [automation] (the workout timer and
 * the rest timer react as to a set saved on the training screen); with `holdRest` its planned drops come next on the
 * training screen (EFF-04), so the rest timer waits for them.
 *
 * Refused ([SetDoneResult.Refused], [PlannedSets.doneRefusal]): a set that is gone or done already, and a planned
 * drop whose set is still planned. Values the exercise does not allow are refused before anything is read
 * ([SetDoneResult.Invalid]).
 */
class MarkPlannedSetDoneUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
        private val settings: SettingsRepository,
        private val automation: SetAutomation,
    ) {
        private val rule = RecordRule(PersonalRecords::recordSetIds)

        suspend operator fun invoke(
            exercise: Exercise,
            setId: Long,
            values: SetValues,
            effort: EffortEdit = EffortEdit.Keep,
            holdRest: Boolean = false,
        ): SetDoneResult {
            val stored = values.forType(exercise.type)
            val probe =
                WorkoutSet(
                    exerciseId = exercise.id,
                    date = LocalDate.MIN,
                    weightKg = stored.weightKg,
                    reps = stored.reps,
                    distanceMetres = stored.distanceMetres,
                    distanceUnit = stored.distanceUnit,
                    durationSeconds = stored.durationSeconds,
                )
            SetValidation.validate(exercise.type, probe)?.let { return SetDoneResult.Invalid(it) }
            val result = workouts.markSetDone(setId, stored, effort, settings.dropWeightRule(exercise), rule)
            if (result is SetDoneResult.Done) automation.afterSave(result.set, SetOrigin.LOGGED, holdRest)
            return result
        }
    }

/**
 * "Remove planned sets" (EFF-01; the menu entry is EFF-06): deletes every planned set of [date][invoke] and nothing
 * else, in one transaction, and returns how many sets that was (a set with its planned drops once). Planned sets hold
 * no record, so the marks stay.
 */
class RemovePlannedSetsUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
    ) {
        suspend operator fun invoke(date: LocalDate): Int = workouts.deletePlannedSets(date)
    }

/**
 * The planned drops of a set are saved or left (EFF-04): the training screen's form stood on them after the set was
 * saved or ticked ([trigger]), with the rest timer held back; now what that save or tick would have started starts
 * ([SetAutomation.afterPlannedDrops]) for the set [setId] (the last one saved of the chain). Nothing for a set that is
 * gone. When the screen is left while the form stands on them, [afterLeaving] does the same on [scope], which outlives
 * the screen.
 */
class FinishPlannedDropsUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
        private val automation: SetAutomation,
        @param:ApplicationScope private val scope: CoroutineScope,
    ) {
        /** [invoke] for a screen that is being left, so it cannot wait for the work itself. */
        fun afterLeaving(
            setId: Long,
            trigger: RestTrigger,
        ) {
            scope.launch { invoke(setId, trigger) }
        }

        suspend operator fun invoke(
            setId: Long,
            trigger: RestTrigger,
        ) {
            val set = workouts.getSet(setId) ?: return
            automation.afterPlannedDrops(set, trigger)
        }
    }
