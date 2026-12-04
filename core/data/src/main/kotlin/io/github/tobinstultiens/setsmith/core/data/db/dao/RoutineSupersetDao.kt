package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import io.github.tobinstultiens.setsmith.core.data.db.entity.RoutineSupersetEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.RoutineSupersetExerciseEntity
import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineSupersetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetSelection
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSuperset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult
import kotlinx.coroutines.flow.Flow

/** One member of a routine superset with its superset's columns, as [ROUTINE_SUPERSET_MEMBER_COLUMNS] reads them. */
internal data class RoutineSupersetMemberRow(
    val id: Long,
    val dayId: Long,
    val name: String,
    val color: Int,
    val restAfterFullRound: Boolean,
    val routineExerciseId: Long,
)

/** The columns of a [RoutineSupersetMemberRow], members in the day's order. */
internal const val ROUTINE_SUPERSET_MEMBER_COLUMNS =
    """
    su.id AS id, su.routine_day_id AS dayId, su.name AS name, su.color AS color,
    su.rest_after_full_round AS restAfterFullRound, m.routine_exercise_id AS routineExerciseId
    FROM routine_superset AS su
    JOIN routine_superset_exercise AS m ON m.superset_id = su.id
    JOIN routine_exercise AS e ON e.id = m.routine_exercise_id
    """

/**
 * The routine supersets these rows describe, rows in the day's order: each with its members in that order, the
 * supersets ordered by where their first member is.
 */
internal fun List<RoutineSupersetMemberRow>.toRoutineSupersets(): List<RoutineSuperset> =
    groupBy { it.id }.values.map { members ->
        val first = members.first()
        RoutineSuperset(
            id = first.id,
            dayId = first.dayId,
            name = first.name,
            color = first.color,
            routineExerciseIds = members.map { it.routineExerciseId },
            restAfterFullRound = first.restAfterFullRound,
        )
    }

/** The single statements of [RoutineSupersetDao]: the app calls its transactions. */
internal interface RoutineSupersetStatements {
    @Query(
        "SELECT $ROUTINE_SUPERSET_MEMBER_COLUMNS WHERE su.routine_day_id = :dayId ORDER BY e.position, e.id",
    )
    fun observeRoutineSupersetRows(dayId: Long): Flow<List<RoutineSupersetMemberRow>>

    @Query(
        "SELECT $ROUTINE_SUPERSET_MEMBER_COLUMNS WHERE su.routine_day_id = :dayId ORDER BY e.position, e.id",
    )
    suspend fun routineSupersetRows(dayId: Long): List<RoutineSupersetMemberRow>

    @Query("SELECT * FROM routine_superset WHERE id = :id")
    suspend fun getRoutineSuperset(id: Long): RoutineSupersetEntity?

    /** The ids of the routine exercises of [dayId], in the day's order. */
    @Query("SELECT id FROM routine_exercise WHERE routine_day_id = :dayId ORDER BY position, id")
    suspend fun routineExerciseOrder(dayId: Long): List<Long>

    @Query("SELECT position FROM routine_exercise WHERE routine_day_id = :dayId ORDER BY position, id")
    suspend fun routineExercisePositions(dayId: Long): List<Int>

    @Insert
    suspend fun insertRoutineSuperset(superset: RoutineSupersetEntity): Long

    @Insert
    suspend fun insertRoutineSupersetMembers(members: List<RoutineSupersetExerciseEntity>)

    @Query(
        "UPDATE routine_superset SET name = :name, color = :color, rest_after_full_round = :restAfterFullRound " +
            "WHERE id = :id",
    )
    suspend fun setRoutineSupersetSettings(
        id: Long,
        name: String,
        color: Int,
        restAfterFullRound: Boolean,
    ): Int

    @Query("DELETE FROM routine_superset_exercise WHERE superset_id = :supersetId AND routine_exercise_id = :id")
    suspend fun deleteRoutineSupersetMember(
        supersetId: Long,
        id: Long,
    ): Int

    /** Deletes the superset [id]; its member rows go with it through the foreign key. */
    @Query("DELETE FROM routine_superset WHERE id = :id")
    suspend fun deleteRoutineSuperset(id: Long): Int

    @Query("UPDATE routine_exercise SET position = :position WHERE id = :id")
    suspend fun setRoutineExercisePosition(
        id: Long,
        position: Int,
    )
}

/**
 * The supersets of routine days (RTN-03). [RoutineDao] extends this interface, so the routine writes that carry
 * supersets along (copying a routine, "Add from workout", reordering a day) use these statements in their own
 * transaction. Every write is one write transaction that reads the day as it is now, checks it with the domain rules
 * ([SupersetRules], [RoutineSupersetRules]) and writes the superset rows and, where the order of the day has to change
 * to keep each superset together ([SupersetOrder]), only the positions that change. A superset left with fewer than
 * two members, and a member moved to another day, are handled by the database's triggers (`Migration11To12`), in the
 * same transaction.
 */
internal interface RoutineSupersetDao : RoutineSupersetStatements {
    /** The supersets of [dayId], as [toRoutineSupersets] makes them. */
    suspend fun routineSupersetsOf(dayId: Long): List<RoutineSuperset> = routineSupersetRows(dayId).toRoutineSupersets()

    /** Gives the exercises of [dayId] the positions 0, 1, 2, ... of [order], writing only those that change. */
    suspend fun storeRoutineDayOrder(
        dayId: Long,
        order: List<Long>,
    ) {
        val stored = routineExerciseOrder(dayId)
        val positions = stored.zip(routineExercisePositions(dayId)).toMap()
        ListOrdering.reconcile(order, stored).forEachIndexed { index, id ->
            if (positions[id] != index) setRoutineExercisePosition(id, index)
        }
    }

    /** Stores a superset of [dayId] with [members] (routine exercise ids of the day) and [settings]; returns its id. */
    suspend fun insertRoutineSupersetWith(
        dayId: Long,
        members: List<Long>,
        settings: SupersetSettings,
    ): Long {
        val stored = SupersetRules.normalized(settings)
        val id =
            insertRoutineSuperset(
                RoutineSupersetEntity(
                    dayId = dayId,
                    name = stored.name,
                    color = stored.color,
                    restAfterFullRound = stored.restAfterFullRound,
                ),
            )
        insertRoutineSupersetMembers(members.distinct().map { RoutineSupersetExerciseEntity(it, id) })
        return id
    }

    /** See `RoutineSupersetRepository.createRoutineSuperset`. */
    @Transaction
    suspend fun createRoutineSupersetIn(
        dayId: Long,
        routineExerciseIds: List<Long>,
        settings: SupersetSettings,
    ): SupersetWriteResult {
        val order = routineExerciseOrder(dayId)
        val existing = routineSupersetsOf(dayId)
        val allowed = RoutineSupersetRules.selection(routineExerciseIds, order, existing) == SupersetSelection.Create
        if (!allowed || !SupersetRules.isValid(settings)) return SupersetWriteResult.Refused
        val members = routineExerciseIds.distinct()
        val id = insertRoutineSupersetWith(dayId, members, settings)
        val groups = existing.map { it.routineExerciseIds } + listOf(members)
        storeRoutineDayOrder(dayId, SupersetOrder.grouped(order, groups))
        return SupersetWriteResult.Done(id)
    }

    /** See `RoutineSupersetRepository.addToRoutineSuperset`. */
    @Transaction
    suspend fun addToRoutineSupersetIn(
        id: Long,
        routineExerciseIds: List<Long>,
    ): SupersetWriteResult {
        val dayId = getRoutineSuperset(id)?.dayId
        val order = dayId?.let { routineExerciseOrder(it) }.orEmpty()
        val existing = dayId?.let { routineSupersetsOf(it) }.orEmpty()
        val superset = existing.firstOrNull { it.id == id }
        val added = routineExerciseIds.distinct()
        // Refused when the exercises cannot join it as the day is now.
        val canJoin =
            superset != null &&
                RoutineSupersetRules.selection(superset.routineExerciseIds + added, order, existing) ==
                SupersetSelection.AddTo(id, added)
        if (dayId == null || superset == null || !canJoin) return SupersetWriteResult.Refused
        insertRoutineSupersetMembers(added.map { RoutineSupersetExerciseEntity(it, id) })
        // The added exercises follow the superset's members, in their relative order.
        val withoutAdded = order.filter { it !in added }.toMutableList()
        withoutAdded.addAll(withoutAdded.indexOf(superset.routineExerciseIds.last()) + 1, order.filter { it in added })
        val groups = existing.map { if (it.id == id) it.routineExerciseIds + added else it.routineExerciseIds }
        storeRoutineDayOrder(dayId, SupersetOrder.grouped(withoutAdded, groups))
        return SupersetWriteResult.Done(id)
    }

    /** See `RoutineSupersetRepository.updateRoutineSuperset`. */
    @Transaction
    suspend fun updateRoutineSupersetIn(
        id: Long,
        settings: SupersetSettings,
    ): SupersetWriteResult {
        val current = getRoutineSuperset(id)
        if (current == null || !SupersetRules.isValid(settings, current.color)) return SupersetWriteResult.Refused
        val stored = SupersetRules.normalized(settings)
        setRoutineSupersetSettings(id, stored.name, stored.color, stored.restAfterFullRound)
        return SupersetWriteResult.Done(id)
    }

    /** See `RoutineSupersetRepository.removeFromRoutineSuperset`. */
    @Transaction
    suspend fun removeFromRoutineSupersetIn(
        id: Long,
        routineExerciseId: Long,
    ): SupersetWriteResult {
        val dayId = getRoutineSuperset(id)?.dayId
        val existing = dayId?.let { routineSupersetsOf(it) }.orEmpty()
        val superset = existing.firstOrNull { it.id == id }
        if (dayId == null || superset == null || routineExerciseId !in superset.routineExerciseIds) {
            return SupersetWriteResult.Refused
        }
        val others = existing.filter { it.id != id }.map { it.routineExerciseIds }
        val order =
            SupersetOrder.afterLeaving(
                routineExerciseOrder(dayId),
                others,
                superset.routineExerciseIds,
                routineExerciseId,
            )
        check(
            deleteRoutineSupersetMember(id, routineExerciseId) == 1,
        ) { "Member $routineExerciseId of $id not removed" }
        storeRoutineDayOrder(dayId, order)
        // With fewer than two members left the trigger has dissolved it.
        return SupersetWriteResult.Done(getRoutineSuperset(id)?.id)
    }

    /** See `RoutineSupersetRepository.dissolveRoutineSuperset`. */
    @Transaction
    suspend fun dissolveRoutineSupersetIn(id: Long): SupersetWriteResult =
        if (deleteRoutineSuperset(id) == 1) SupersetWriteResult.Done(null) else SupersetWriteResult.Refused
}
