package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Query
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan

/**
 * The one statement that writes the plan columns of a predefined set (EFF-01), shared by the DAOs that write a plan:
 * [PredefinedSetPlanDao] (the routine's writes) and [ExerciseDao] (a type change clears what depends on removed
 * fields). Each calls it inside its own transaction.
 */
internal interface PredefinedSetPlanWriter {
    /** Writes only the plan columns of the predefined set [id]. */
    @Query("UPDATE predefined_set SET reps_max = :repsMax, effort = :effort, drops = :drops WHERE id = :id")
    suspend fun setPredefinedSetPlan(
        id: Long,
        repsMax: Int?,
        effort: Int?,
        drops: String?,
    )
}

/** Writes [plan] to the plan columns of the predefined set [id]. */
internal suspend fun PredefinedSetPlanWriter.writePlan(
    id: Long,
    plan: PredefinedSetPlan,
) = setPredefinedSetPlan(id, plan.repsMax, plan.effort?.value, plan.drops.code)
