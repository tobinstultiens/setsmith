package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.calc.PlannedSets
import io.github.tobinstultiens.setsmith.core.domain.calc.SetValidation
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.EffortEdit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.SetDoneResult
import io.github.tobinstultiens.setsmith.core.domain.model.SetOrigin
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import java.time.LocalDate
import javax.inject.Inject

/**
 * Makes a planned set done (EFF-01; the screen is EFF-06): the set [setId] of [exercise] gets [values] and, with
 * [EffortEdit.To], the effort from the training screen's effort row (a drop's stays none, [Effort.forSet]), and is no
 * longer planned; its drops that are still planned get their weight again from the new weight by the drop weight rule
 * (`PlannedSets.dropWeightsAfterDone`), and the record marks of the exercise are rebuilt, all in one transaction
 * ([WorkoutRepository.markSetDone]). Then, like any saved set, it is handed to [automation] (the workout timer and
 * the rest timer react as to a set saved on the training screen).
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
            if (result is SetDoneResult.Done) automation.afterSave(result.set, SetOrigin.LOGGED)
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
