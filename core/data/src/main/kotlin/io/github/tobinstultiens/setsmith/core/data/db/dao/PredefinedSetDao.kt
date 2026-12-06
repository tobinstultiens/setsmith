package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import io.github.tobinstultiens.setsmith.core.data.db.StorageCodes
import io.github.tobinstultiens.setsmith.core.data.db.entity.PredefinedSetEntity
import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedPlanRules
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PlanWriteResult
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedDrops
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import kotlinx.coroutines.flow.Flow

/**
 * The predefined sets of the routine exercises (RTN-02). [RoutineDao] extends this interface (Room implements
 * inherited DAO methods), so the database needs no DAO of its own for them, and the routine writes that carry sets
 * along (copying a routine, "Add from workout") use these statements in their own transaction. The writes the app
 * makes each run in one write transaction; Room runs write transactions one at a time, so what such a method reads
 * cannot change before it writes. Deleting a routine exercise deletes its sets through the foreign key.
 */
internal interface PredefinedSetDao {
    @Query("SELECT * FROM predefined_set WHERE routine_exercise_id = :routineExerciseId ORDER BY position, id")
    fun observePredefinedSetsOf(routineExerciseId: Long): Flow<List<PredefinedSetEntity>>

    @Query(
        """
        SELECT predefined_set.* FROM predefined_set
        JOIN routine_exercise ON routine_exercise.id = predefined_set.routine_exercise_id
        WHERE routine_exercise.routine_day_id = :dayId
        ORDER BY routine_exercise.position, routine_exercise.id, predefined_set.position, predefined_set.id
        """,
    )
    fun observePredefinedSetsOfDay(dayId: Long): Flow<List<PredefinedSetEntity>>

    @Query("SELECT * FROM predefined_set WHERE routine_exercise_id = :routineExerciseId ORDER BY position, id")
    suspend fun predefinedSetsOf(routineExerciseId: Long): List<PredefinedSetEntity>

    @Query("SELECT * FROM predefined_set WHERE id = :id")
    suspend fun predefinedSet(id: Long): PredefinedSetEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM routine_exercise WHERE id = :routineExerciseId)")
    suspend fun routineExerciseExists(routineExerciseId: Long): Boolean

    @Query("SELECT MAX(position) FROM predefined_set WHERE routine_exercise_id = :routineExerciseId")
    suspend fun lastPredefinedSetPosition(routineExerciseId: Long): Int?

    // Single statements; the app calls the transactions below or these one-statement writes.

    @Insert
    suspend fun insertPredefinedSet(set: PredefinedSetEntity): Long

    @Query(
        """
        UPDATE predefined_set SET weight_kg = :weightKg, reps = :reps, distance_m = :distanceMetres,
            distance_unit = :distanceUnit, duration_s = :durationSeconds
        WHERE id = :id
        """,
    )
    suspend fun setPredefinedSetValues(
        id: Long,
        weightKg: Double?,
        reps: Int?,
        distanceMetres: Double?,
        distanceUnit: String?,
        durationSeconds: Long?,
    ): Int

    /** Writes only the plan columns of the set [id] (EFF-01). */
    @Query("UPDATE predefined_set SET reps_max = :repsMax, effort = :effort, drops = :drops WHERE id = :id")
    suspend fun setPredefinedSetPlan(
        id: Long,
        repsMax: Int?,
        effort: Int?,
        drops: String?,
    )

    @Query("UPDATE predefined_set SET position = :position WHERE id = :id")
    suspend fun setPredefinedSetPosition(
        id: Long,
        position: Int,
    )

    @Query("DELETE FROM predefined_set WHERE id = :id")
    suspend fun deletePredefinedSetById(id: Long)

    // Transactions.

    /** Stores [values] after the other sets of [routineExerciseId] and returns the id; null if there is no such row. */
    @Transaction
    suspend fun insertPredefinedSetAtEnd(
        routineExerciseId: Long,
        values: PredefinedSetValues,
    ): Long? {
        if (!routineExerciseExists(routineExerciseId)) return null
        val position = (lastPredefinedSetPosition(routineExerciseId) ?: -1) + 1
        return insertPredefinedSet(values.toEntity(routineExerciseId, position))
    }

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
        PredefinedPlanRules.error(values, plan)?.let { return PlanWriteResult.Refused(it) }
        val normalized = PredefinedPlanRules.normalized(values, plan, type)
        writePlan(id, normalized)
        return PlanWriteResult.Saved(normalized)
    }

    /**
     * "Use for all sets" (EFF-04): every other set of the routine exercise of [fromSetId] gets its reps, most reps and
     * target effort ([PredefinedPlanRules.withRangeAndEffortOf]) in one transaction; how many changed, null if gone.
     */
    @Transaction
    suspend fun applyRangeAndEffortToAll(fromSetId: Long): Int? {
        val source = predefinedSet(fromSetId)?.toDomain() ?: return null
        var changed = 0
        for (target in predefinedSetsOf(source.routineExerciseId).map { it.toDomain() }) {
            if (target.id == source.id) continue
            val after = PredefinedPlanRules.withRangeAndEffortOf(target, source)
            if (after == target) continue
            updatePredefinedSet(target.id, after.values)
            writePlan(target.id, after.plan)
            changed++
        }
        return changed
    }

    /** Gives the sets positions 0, 1, 2, ... in the order [ListOrdering.reconcile] makes of [ids]. */
    @Transaction
    suspend fun reorderPredefinedSets(
        routineExerciseId: Long,
        ids: List<Long>,
    ) {
        val stored = predefinedSetsOf(routineExerciseId)
        val order = ListOrdering.reconcile(ids, stored.map { it.id })
        val positions = stored.associate { it.id to it.position }
        order.forEachIndexed { index, id -> if (positions[id] != index) setPredefinedSetPosition(id, index) }
    }
}

/** Writes [values] over the stored values of the set [id]; returns the number of rows changed. */
internal suspend fun PredefinedSetDao.updatePredefinedSet(
    id: Long,
    values: PredefinedSetValues,
): Int =
    setPredefinedSetValues(
        id = id,
        weightKg = values.weightKg,
        reps = values.reps,
        distanceMetres = values.distanceMetres,
        distanceUnit = values.distanceUnit?.let(StorageCodes::of),
        durationSeconds = values.durationSeconds,
    )

/** Writes [plan] to the plan columns of the set [id]. */
internal suspend fun PredefinedSetDao.writePlan(
    id: Long,
    plan: PredefinedSetPlan,
) = setPredefinedSetPlan(id, plan.repsMax, plan.effort?.value, plan.drops.code)

/**
 * The plan of the row (EFF-01). Stored values the rules do not accept read as nothing planned: an effort outside 6 to
 * 10, a drop list that breaks its limits, a most-reps value below the reps.
 */
internal fun PredefinedSetEntity.plan() =
    PredefinedSetPlan(
        repsMax = repsMax?.takeIf { max -> reps != null && max >= reps },
        effort = Effort.ofStored(effort),
        drops = PlannedDrops.ofStored(drops),
    )

/** [this] as the row of a set of the routine exercise [routineExerciseId] at [position]. */
internal fun PredefinedSetValues.toEntity(
    routineExerciseId: Long,
    position: Int,
) = PredefinedSetEntity(
    routineExerciseId = routineExerciseId,
    position = position,
    weightKg = weightKg,
    reps = reps,
    distanceMetres = distanceMetres,
    // The unit belongs to the distance: without one it is not stored.
    distanceUnit = distanceUnit?.takeIf { distanceMetres != null }?.let(StorageCodes::of),
    durationSeconds = durationSeconds,
)

/**
 * The values of the row. A distance stored without its unit (a backup not written by this app) is read as metres, as
 * the column's meaning is metres either way.
 */
internal fun PredefinedSetEntity.values() =
    PredefinedSetValues(
        weightKg = weightKg,
        reps = reps,
        distanceMetres = distanceMetres,
        distanceUnit = distanceMetres?.let { distanceUnit?.let(StorageCodes::distanceUnit) ?: DistanceUnit.METRES },
        durationSeconds = durationSeconds,
    )

internal fun PredefinedSetEntity.toDomain() =
    PredefinedSet(id = id, routineExerciseId = routineExerciseId, position = position, values = values(), plan = plan())
