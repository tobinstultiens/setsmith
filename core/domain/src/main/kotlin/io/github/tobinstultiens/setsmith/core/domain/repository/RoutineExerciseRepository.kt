package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetOrder
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedExercise
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedSuperset
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineExercise
import kotlinx.coroutines.flow.Flow

/**
 * The exercises of the routine days (RTN-01), in their order. The same exercise may be in a day more than once and
 * in several days. Deleting an exercise from the database removes it from every routine. All functions are
 * main-safe; every write is one transaction.
 */
interface RoutineExerciseRepository {
    /** The exercises of the day [dayId] in order; emits again whenever they change. */
    fun observeDayExercises(dayId: Long): Flow<List<RoutineExercise>>

    /**
     * Adds [exerciseIds] in the given order after the exercises the day [dayId] has, in one transaction; an id
     * may repeat and may already be in the day. Ids of exercises that no longer exist are skipped. False if there
     * is no such day (nothing is added).
     */
    suspend fun addExercisesToDay(
        dayId: Long,
        exerciseIds: List<Long>,
    ): Boolean

    /**
     * Adds [exercises] in the given order after the exercises the day [dayId] has, each with its predefined sets in
     * order (RTN-02, "Add from workout"), and makes the [supersets] of them (RTN-03), all in one transaction.
     * Exercises that no longer exist are skipped with their sets; a superset left with fewer than two of its
     * exercises added is not made. False if there is no such day (nothing is added).
     */
    suspend fun addPlannedExercisesToDay(
        dayId: Long,
        exercises: List<PlannedExercise>,
        supersets: List<PlannedSuperset> = emptyList(),
    ): Boolean

    /** The routine exercise [id], or null once there is none; emits again whenever it changes (moved, reordered). */
    fun observeDayExercise(id: Long): Flow<RoutineExercise?>

    /**
     * Stores [ids] (routine exercise ids) as the order of the day [dayId], in one transaction, reconciled with what
     * the day holds then ([ListOrdering.reconcile]) and with every superset of the day kept together
     * ([SupersetOrder.reconcile], RTN-03).
     */
    suspend fun reorderDayExercises(
        dayId: Long,
        ids: List<Long>,
    )

    /**
     * Moves the routine exercise [id] to the end of the day [targetDayId] of the same routine, in one transaction.
     * It leaves its superset (RTN-03), which dissolves with fewer than two members left. False, and nothing changes,
     * if either does not exist or the target day belongs to another routine.
     */
    suspend fun moveExerciseToDay(
        id: Long,
        targetDayId: Long,
    ): Boolean

    /**
     * Removes the routine exercise [id] from its day with its predefined sets and its place in a superset (which
     * dissolves with fewer than two members left); the exercise itself stays. Does nothing if it is gone.
     */
    suspend fun removeExerciseFromDay(id: Long)
}
