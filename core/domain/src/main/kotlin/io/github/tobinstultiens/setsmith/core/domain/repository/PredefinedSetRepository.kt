package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedSetRules
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import kotlinx.coroutines.flow.Flow

/**
 * The predefined sets of the routine exercises (RTN-02), each routine exercise's in their order. They belong to their
 * routine exercise: deleting it (or its day, its routine or the exercise itself) deletes them, copying the routine
 * copies them and moving it to another day keeps them. The caller applies [PredefinedSetRules.forType] to the values
 * it stores. All functions are main-safe; every write is one transaction.
 */
interface PredefinedSetRepository {
    /** The predefined sets of the routine exercise [routineExerciseId] in order; emits again whenever they change. */
    fun observePredefinedSets(routineExerciseId: Long): Flow<List<PredefinedSet>>

    /**
     * The predefined sets of every exercise of the routine day [dayId], ordered by routine exercise (the day's order)
     * and then by their own order; emits again whenever they change.
     */
    fun observeDayPredefinedSets(dayId: Long): Flow<List<PredefinedSet>>

    /**
     * Stores [values] as a new set after the other sets of the routine exercise [routineExerciseId] and returns its
     * id; null if there is no such routine exercise (nothing is stored).
     */
    suspend fun addPredefinedSet(
        routineExerciseId: Long,
        values: PredefinedSetValues,
    ): Long?

    /** Replaces the values of the set [id], keeping its place; false if there is no such set. */
    suspend fun updatePredefinedSet(
        id: Long,
        values: PredefinedSetValues,
    ): Boolean

    /** Deletes the set [id]; the others keep their order. Does nothing if it is gone. */
    suspend fun deletePredefinedSet(id: Long)

    /**
     * Stores [ids] as the order of the sets of the routine exercise [routineExerciseId], in one transaction, reconciled
     * with the sets it has then ([ListOrdering.reconcile]), so a set added or deleted meanwhile is neither lost nor
     * brought back.
     */
    suspend fun reorderPredefinedSets(
        routineExerciseId: Long,
        ids: List<Long>,
    )
}
