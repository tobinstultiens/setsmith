package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Transaction
import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedPlanRules
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PlanWriteResult
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues

/**
 * The plans of the predefined sets (EFF-01): a rep range's "to", a target effort and planned drops, on top of
 * [PredefinedSetDao], written through [PredefinedSetPlanWriter]. [RoutineDao] extends this interface as it extends [PredefinedSetDao]; it is an interface of its
 * own only to keep each under the limit of functions per interface. Each write is one transaction, and Room runs
 * write transactions one at a time, so what it reads cannot change before it writes.
 */
internal interface PredefinedSetPlanDao :
    PredefinedSetDao,
    PredefinedSetPlanWriter {
    // Transactions.

    /**
     * Writes [values] over the stored values of the set [id] and lets its plan follow them
     * ([PredefinedPlanRules.afterValues]) in one transaction; returns the number of rows changed (0 if it is gone).
     */
    @Transaction
    suspend fun updatePredefinedSetAndPlan(
        id: Long,
        values: PredefinedSetValues,
    ): Int {
        val row = predefinedSet(id) ?: return 0
        val written = updatePredefinedSet(id, values)
        val plan = row.plan()
        val after = PredefinedPlanRules.afterValues(values, plan)
        if (after != plan) writePlan(id, after)
        return written
    }

    /**
     * Writes [plan] as the plan of the set [id] (EFF-01) if it goes with the set's stored values
     * ([PredefinedPlanRules.error]), normalised for them and for [type] ([PredefinedPlanRules.normalized]), in one
     * transaction.
     */
    @Transaction
    suspend fun updatePredefinedSetPlan(
        id: Long,
        plan: PredefinedSetPlan,
        type: ExerciseType,
    ): PlanWriteResult {
        val row = predefinedSet(id) ?: return PlanWriteResult.NotFound
        val values = row.values()
        val error = PredefinedPlanRules.error(values, plan)
        return if (error != null) {
            PlanWriteResult.Refused(error)
        } else {
            val normalized = PredefinedPlanRules.normalized(values, plan, type)
            writePlan(id, normalized)
            PlanWriteResult.Saved(normalized)
        }
    }

    /**
     * Stores [values] after the other sets of [routineExerciseId] with [plan] as [updatePredefinedSetPlan] writes it
     * (none when refused), in one transaction (EFF-04); the new id, null if there is no such routine exercise.
     */
    @Transaction
    suspend fun insertPredefinedSetWithPlan(
        routineExerciseId: Long,
        values: PredefinedSetValues,
        plan: PredefinedSetPlan,
        type: ExerciseType,
    ): Long? {
        val id = insertPredefinedSetAtEnd(routineExerciseId, values) ?: return null
        if (plan != PredefinedSetPlan.None) updatePredefinedSetPlan(id, plan, type)
        return id
    }

    /**
     * [updatePredefinedSetAndPlan] and then [updatePredefinedSetPlan] for the set [id], with [rangeAndEffortForAll]
     * also [applyRangeAndEffortToAll], in one transaction (EFF-04); false if it is gone.
     */
    @Transaction
    suspend fun updatePredefinedSetWithPlan(
        id: Long,
        values: PredefinedSetValues,
        plan: PredefinedSetPlan,
        type: ExerciseType,
        rangeAndEffortForAll: Boolean,
    ): Boolean {
        if (updatePredefinedSetAndPlan(id, values) == 0) return false
        updatePredefinedSetPlan(id, plan, type)
        if (rangeAndEffortForAll) applyRangeAndEffortToAll(id)
        return true
    }

    /**
     * "Use for all sets" (EFF-04): every other set of the routine exercise of [fromSetId] gets its reps, most reps and
     * target effort ([PredefinedPlanRules.withRangeAndEffortOf]) in one transaction; how many changed, null if gone.
     */
    @Transaction
    suspend fun applyRangeAndEffortToAll(fromSetId: Long): Int? {
        val source = predefinedSet(fromSetId)?.toDomain() ?: return null
        val changed =
            predefinedSetsOf(source.routineExerciseId)
                .map { it.toDomain() }
                .filter { it.id != source.id }
                .map { PredefinedPlanRules.withRangeAndEffortOf(it, source) to it }
                .filter { (after, before) -> after != before }
                .map { it.first }
        for (after in changed) {
            updatePredefinedSet(after.id, after.values)
            writePlan(after.id, after.plan)
        }
        return changed.size
    }
}
