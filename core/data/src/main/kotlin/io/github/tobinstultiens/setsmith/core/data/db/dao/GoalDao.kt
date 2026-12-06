package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import io.github.tobinstultiens.setsmith.core.data.db.GoalTypeCodes
import io.github.tobinstultiens.setsmith.core.data.db.StorageCodes
import io.github.tobinstultiens.setsmith.core.data.db.entity.GoalEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutSetEntity
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalRules
import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Exercise goals (PRG-07). The writes the app makes ([insertAtEnd], [updateIfValid], [deleteById], [reorder]) each
 * run in one write transaction; Room runs write transactions one at a time, so what such a method reads (the
 * exercise's type, the stored positions) cannot change before it writes. A goal is only stored for an exercise that
 * exists and whose type it applies to ([GoalRules.isValid]). Deleting an exercise deletes its goals through the
 * foreign key; a type change deletes those that no longer apply ([ExerciseDao.updateWithHistory]).
 */
@Dao
internal interface GoalDao {
    @Query("SELECT * FROM goal ORDER BY position, id")
    fun observeAll(): Flow<List<GoalEntity>>

    /**
     * Every done set of an exercise that has a goal (planned sets count nowhere, EFF-01), by date, position and id;
     * emits again when sets or goals change.
     */
    @Query(
        """
        SELECT * FROM workout_set WHERE exercise_id IN (SELECT exercise_id FROM goal) AND is_planned = 0
        ORDER BY date, set_order, id
        """,
    )
    fun observeGoalSets(): Flow<List<WorkoutSetEntity>>

    @Query("SELECT * FROM goal ORDER BY position, id")
    suspend fun getAll(): List<GoalEntity>

    /** The stored type code of the exercise [exerciseId], or null if there is no such exercise. */
    @Query("SELECT type FROM exercise WHERE id = :exerciseId")
    suspend fun exerciseTypeOf(exerciseId: Long): String?

    @Query("SELECT MAX(position) FROM goal")
    suspend fun lastPosition(): Int?

    // Single statements; the app calls the transactions below or these one-statement writes.

    @Insert
    suspend fun insert(goal: GoalEntity): Long

    /** Writes everything of the goal [id] but its position; the number of rows written (0 if it is gone). */
    @Query(
        """
        UPDATE goal SET exercise_id = :exerciseId, goal_type = :goalType, target = :target,
            start_date = :startDate, end_date = :endDate
        WHERE id = :id
        """,
    )
    suspend fun setValues(
        id: Long,
        exerciseId: Long,
        goalType: String,
        target: Double,
        startDate: LocalDate?,
        endDate: LocalDate?,
    ): Int

    @Query("UPDATE goal SET position = :position WHERE id = :id")
    suspend fun setPosition(
        id: Long,
        position: Int,
    )

    /** Deletes the goal [id]; the number of rows deleted. */
    @Query("DELETE FROM goal WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    // Transactions.

    /** Stores [goal] after every other goal and returns its id; null if its exercise is gone or it is not valid. */
    @Transaction
    suspend fun insertAtEnd(goal: Goal): Long? {
        if (!isValid(goal)) return null
        val position = (lastPosition() ?: -1) + 1
        return insert(goal.toEntity(position))
    }

    /** Writes [goal] over the stored goal with its id, keeping its place; false if it is gone or not valid. */
    @Transaction
    suspend fun updateIfValid(goal: Goal): Boolean {
        if (!isValid(goal)) return false
        return setValues(
            id = goal.id,
            exerciseId = goal.exerciseId,
            goalType = GoalTypeCodes.of(goal.type),
            target = goal.target,
            startDate = goal.start,
            endDate = goal.end,
        ) == 1
    }

    /** Gives the goals positions 0, 1, 2, ... in the order [ListOrdering.reconcile] makes of [ids]. */
    @Transaction
    suspend fun reorder(ids: List<Long>) {
        val stored = getAll()
        val order = ListOrdering.reconcile(ids, stored.map { it.id })
        val positions = stored.associate { it.id to it.position }
        order.forEachIndexed { index, id -> if (positions[id] != index) setPosition(id, index) }
    }
}

private suspend fun GoalDao.isValid(goal: Goal): Boolean {
    val type = exerciseTypeOf(goal.exerciseId)?.let(StorageCodes::exerciseType) ?: return false
    return GoalRules.isValid(goal, type)
}

internal fun Goal.toEntity(position: Int) =
    GoalEntity(
        exerciseId = exerciseId,
        goalType = GoalTypeCodes.of(type),
        target = target,
        startDate = start,
        endDate = end,
        position = position,
    )

/** The goal of the row, or null if its type code is one this version does not know. */
internal fun GoalEntity.toDomainOrNull(): Goal? =
    GoalTypeCodes.typeOrNull(goalType)?.let { type ->
        Goal(
            id = id,
            exerciseId = exerciseId,
            type = type,
            target = target,
            start = startDate,
            end = endDate,
            position = position,
        )
    }
