package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.SetError
import io.github.tobinstultiens.setsmith.core.domain.calc.SetValidation
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.SetOrigin
import io.github.tobinstultiens.setsmith.core.domain.model.SetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import java.time.LocalDate
import javax.inject.Inject

/** What happened when a set was saved or updated. */
sealed interface SaveSetResult {
    /**
     * The set is stored; [set] is it as stored, with the personal record mark it has after the marks of its
     * exercise were rebuilt. [isNewRecord] when the set holds a record it did not hold before (a tie does not
     * count): the training screen then tells the user.
     */
    data class Saved(
        val set: WorkoutSet,
        val isNewRecord: Boolean = false,
    ) : SaveSetResult

    /** The values are not allowed; nothing was written. */
    data class Invalid(
        val error: SetError,
    ) : SaveSetResult

    /** There is no set to update; nothing was written. */
    data object NotFound : SaveSetResult
}

/**
 * Adds a new set after the exercise's sets of that day, if its values are valid, and rebuilds the personal record
 * marks of the exercise. Values the exercise's type does not record are stored as zero. The stored set is then handed
 * to [automation]: it may start the workout timer (LOG-10, the first set of today) or the rest timer (TLS-01) when
 * the set comes from the user ([SetOrigin.LOGGED]: the Track tab or a calculator); copied sets never do. The set's
 * [effort][invoke] (EFF-01) is stored with it; it takes part in no calculation. A copy (`CopySetsUseCase`) also brings
 * the set's plan and its drops: those the save rule allows are stored right after it as its drops, in the same
 * transaction ([WorkoutRepository.addSetWithDrops]), each with its values, plan and drop percentage, without effort.
 */
class SaveSetUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
        private val rebuildRecords: RebuildPersonalRecordsUseCase,
        private val automation: SetAutomation,
    ) {
        suspend operator fun invoke(
            exercise: Exercise,
            date: LocalDate,
            values: SetValues,
            origin: SetOrigin = SetOrigin.LOGGED,
            effort: Effort? = null,
            plan: SetPlan = SetPlan.None,
            drops: List<WorkoutSet> = emptyList(),
        ): SaveSetResult {
            val stored = values.forType(exercise.type)
            val set =
                WorkoutSet(
                    exerciseId = exercise.id,
                    date = date,
                    weightKg = stored.weightKg,
                    reps = stored.reps,
                    distanceMetres = stored.distanceMetres,
                    distanceUnit = stored.distanceUnit,
                    durationSeconds = stored.durationSeconds,
                    effort = effort,
                    plan = plan,
                )
            SetValidation.validate(exercise.type, set)?.let { return SaveSetResult.Invalid(it) }
            val chained =
                drops.map { it.storedFor(exercise) }.filter {
                    SetValidation.validate(exercise.type, it) ==
                        null
                }
            val added = if (chained.isEmpty()) workouts.addSet(set) else workouts.addSetWithDrops(set, chained)
            rebuildRecords(exercise.id)
            val marked = workouts.getSet(added.id) ?: added
            automation.afterSave(added, origin)
            return SaveSetResult.Saved(marked, isNewRecord = marked.isPersonalRecord)
        }
    }

/** [this] drop as a new drop of [exercise] is stored: its values for the type, plan and percentage; nothing else. */
private fun WorkoutSet.storedFor(exercise: Exercise): WorkoutSet {
    val stored = SetValues.of(this).forType(exercise.type)
    return WorkoutSet(
        exerciseId = exercise.id,
        date = date,
        weightKg = stored.weightKg,
        reps = stored.reps,
        distanceMetres = stored.distanceMetres,
        distanceUnit = stored.distanceUnit,
        durationSeconds = stored.durationSeconds,
        setType = SetType.DROP,
        plan = plan,
        dropPercent = dropPercent,
    )
}
