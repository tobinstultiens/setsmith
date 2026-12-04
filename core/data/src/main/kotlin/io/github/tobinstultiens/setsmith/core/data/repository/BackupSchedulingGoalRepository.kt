package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.repository.GoalRepository

/**
 * The [GoalRepository] the app gets: [goals], plus a reschedule of the automatic backup (DAT-02) after every write
 * that changed something, as goals are part of the user's data (see [BackupSchedulingWorkoutRepository]). A refused
 * write changed nothing and schedules nothing, and neither does one that throws. A reorder always schedules.
 *
 * Reads (`observe...`) pass through unchanged; a test fails if a new write is not overridden here. Scheduling never
 * makes a change fail: the change is stored first, and a scheduling error is only logged.
 */
internal class BackupSchedulingGoalRepository(
    private val goals: GoalRepository,
    private val scheduler: AutomaticBackupScheduler,
) : GoalRepository by goals {
    override suspend fun addGoal(goal: Goal): Long? =
        goals.addGoal(goal).also { if (it != null) scheduler.scheduleAfterChangeQuietly() }

    override suspend fun updateGoal(goal: Goal): Boolean =
        goals.updateGoal(goal).also { if (it) scheduler.scheduleAfterChangeQuietly() }

    override suspend fun deleteGoal(id: Long): Boolean =
        goals.deleteGoal(id).also { if (it) scheduler.scheduleAfterChangeQuietly() }

    override suspend fun reorderGoals(ids: List<Long>) {
        goals.reorderGoals(ids)
        scheduler.scheduleAfterChangeQuietly()
    }
}
