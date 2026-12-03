package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseReplacement
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseRemoval
import java.time.LocalDate

/**
 * The writes that rearrange one day's workout after the fact (LOG-07), split off from [WorkoutRepository] so that
 * interface stays within the detekt limit of functions per interface. [WorkoutRepository] extends it; there is no
 * separate implementation, so the automatic backup is scheduled after these writes like after every other.
 *
 * Each write reads what it needs and writes in one transaction, and touches only the sets of [date][reorderSets]:
 * other days are never changed. All functions are main-safe.
 */
interface WorkoutDayWriter {
    /**
     * Stores [setIds] as the order of the sets of [exerciseId] on [date] and renumbers them 1, 2, 3, ... in that
     * order ([WorkoutOrder.renumbered] against the sets stored then). Only the set order changes: values,
     * comments, ticks and record marks stay with their sets.
     */
    suspend fun reorderSets(
        date: LocalDate,
        exerciseId: Long,
        setIds: List<Long>,
    )

    /**
     * Stores [exerciseIds] as the order of the exercises of [date] ([WorkoutOrder.positions] against the exercises
     * that have sets that day then). Only the exercise positions change.
     */
    suspend fun reorderExercises(
        date: LocalDate,
        exerciseIds: List<Long>,
    )

    /**
     * Moves the sets of [fromExerciseId] on [date] to [toExerciseId] as [ExerciseReplacement.moves] says, keeping
     * their values, comments and ticks, and returns how many sets moved (0 when it had none that day). The caller
     * checks that the replacement is allowed ([ExerciseReplacement.isAllowed]).
     */
    suspend fun moveSetsToExercise(
        date: LocalDate,
        fromExerciseId: Long,
        toExerciseId: Long,
    ): Int

    /**
     * Deletes the sets of [exerciseIds] on [date] with their comments, but only if what that removes is still
     * [confirmed] (`WorkoutRemoval.of`). Counting and deleting happen in one transaction. The day's workout comment
     * and the sets of other days stay.
     */
    suspend fun deleteExercisesOn(
        date: LocalDate,
        exerciseIds: List<Long>,
        confirmed: WorkoutExerciseRemoval,
    ): WorkoutExerciseDeletion
}
