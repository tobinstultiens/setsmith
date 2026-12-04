package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.GoalRules
import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import kotlinx.coroutines.flow.Flow

/**
 * The exercise goals (PRG-07). Goals are the user's data: every write reschedules the automatic backup (DAT-02).
 * All functions are main-safe.
 *
 * Each write reads what it depends on and writes in one transaction, so a goal is only stored for an exercise that
 * exists and whose type the goal's type applies to at that moment ([GoalRules.isValid]); a type change of the
 * exercise deletes the goals that no longer apply in its own transaction (`ExerciseRepository.updateExercise`), and
 * deleting the exercise deletes its goals. Deleting workout history leaves goals alone.
 */
interface GoalRepository {
    /** Every goal in the user's order (position, then id); emits again whenever goals change. */
    fun observeGoals(): Flow<List<Goal>>

    /**
     * Every logged set of every exercise that has a goal, on any date, ordered by date, set order and id: what the
     * current values are computed from. Emits again whenever those sets or the goals change.
     */
    fun observeGoalSets(): Flow<List<WorkoutSet>>

    /**
     * Stores [goal] (its id and position ignored) after the other goals and returns its new id; null when nothing was
     * stored because the exercise does not exist or [GoalRules.isValid] refuses the goal for its type.
     */
    suspend fun addGoal(goal: Goal): Long?

    /**
     * Stores the exercise, type, target and dates of [goal] over the goal with its id, keeping its position. False
     * when nothing was stored: no such goal or exercise, or [GoalRules.isValid] refuses it.
     */
    suspend fun updateGoal(goal: Goal): Boolean

    /** Deletes the goal [id]; false if there was none. */
    suspend fun deleteGoal(id: Long): Boolean

    /**
     * Stores [ids] as the order of the goals, in one transaction. Goals deleted meanwhile are dropped and goals added
     * meanwhile follow at the end ([ListOrdering.reconcile]).
     */
    suspend fun reorderGoals(ids: List<Long>)
}
