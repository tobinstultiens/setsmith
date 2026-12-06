package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedPlanRules
import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedSetRules
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PlanWriteResult
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan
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

    /**
     * Replaces the values of the set [id], keeping its place; false if there is no such set. Its plan (EFF-01) follows
     * the new values in the same transaction ([PredefinedPlanRules.afterValues]: a range whose reps were cleared, or
     * now reach its most reps, ends).
     */
    suspend fun updatePredefinedSet(
        id: Long,
        values: PredefinedSetValues,
    ): Boolean

    /**
     * Writes the plan of the set [id] (EFF-01): refused when it does not go with the set's stored values
     * ([PredefinedPlanRules.error]), otherwise stored as [PredefinedPlanRules.normalized] makes it for an exercise of
     * [type]. Reading the values and writing are one transaction; the values are not touched.
     */
    suspend fun updatePredefinedSetPlan(
        id: Long,
        plan: PredefinedSetPlan,
        type: ExerciseType,
    ): PlanWriteResult

    /**
     * Stores [values] as a new set after the others of the routine exercise [routineExerciseId] with [plan] (EFF-04),
     * in one transaction: the plan as [updatePredefinedSetPlan] writes it, the set without it when it is refused.
     * Returns the new set's id; null if there is no such routine exercise (nothing is stored).
     */
    suspend fun addPredefinedSetWithPlan(
        routineExerciseId: Long,
        values: PredefinedSetValues,
        plan: PredefinedSetPlan,
        type: ExerciseType,
    ): Long?

    /**
     * Writes [values] and then [plan] over the set [id] (EFF-04), as [updatePredefinedSet] and
     * [updatePredefinedSetPlan] do, and with [rangeAndEffortForAll] gives the other sets its reps range and effort
     * ([applyRangeAndEffortToAll]), all in one transaction. False if there is no such set (nothing is stored).
     */
    suspend fun updatePredefinedSetWithPlan(
        id: Long,
        values: PredefinedSetValues,
        plan: PredefinedSetPlan,
        type: ExerciseType,
        rangeAndEffortForAll: Boolean,
    ): Boolean

    /**
     * "Use for all sets" (EFF-04): gives every other set of the routine exercise of the set [fromSetId] its reps, most
     * reps and target effort ([PredefinedPlanRules.withRangeAndEffortOf]; their other values and planned drops stay),
     * in one transaction. Returns how many sets changed, or null if there is no such set.
     */
    suspend fun applyRangeAndEffortToAll(fromSetId: Long): Int?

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
