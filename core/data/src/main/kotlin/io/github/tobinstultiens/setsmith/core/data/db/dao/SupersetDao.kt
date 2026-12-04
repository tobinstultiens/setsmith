package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import io.github.tobinstultiens.setsmith.core.data.db.entity.SupersetEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.SupersetExerciseEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutSetEntity
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetSelection
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Supersets of the logged workouts (LOG-11). Every write is one write transaction that reads the day as it is now,
 * checks it with the domain rules ([SupersetRules]) and writes the superset rows and, where the order of the day has
 * to change to keep each superset together ([SupersetOrder]), only the `exercise_position` of the sets whose position
 * changes. No other column of a set is ever written here. A superset left with fewer than two members is removed by
 * the database's trigger (`Migration7To8`), in the same transaction.
 */
@Dao
internal abstract class SupersetDao {
    @Query("SELECT $SUPERSET_MEMBER_COLUMNS WHERE su.date = :date")
    abstract fun observeRowsOn(date: LocalDate): Flow<List<SupersetMemberRow>>

    @Query("SELECT $SUPERSET_MEMBER_COLUMNS WHERE su.date = :date")
    abstract suspend fun getRowsOn(date: LocalDate): List<SupersetMemberRow>

    /**
     * The members of the [limit] latest supersets before [before]: by date, newest first, and within a date by where
     * the superset's first member is in the day.
     */
    @Query(
        """
        SELECT $SUPERSET_MEMBER_COLUMNS
        WHERE su.id IN (
            SELECT r.id FROM superset AS r
            WHERE r.date < :before
            ORDER BY r.date DESC,
                (SELECT MIN(s.exercise_position) FROM superset_exercise AS rm
                    JOIN workout_set AS s ON s.date = rm.date AND s.exercise_id = rm.exercise_id
                    WHERE rm.superset_id = r.id),
                r.id
            LIMIT :limit
        )
        """,
    )
    abstract fun observeRecentRows(
        before: LocalDate,
        limit: Int,
    ): Flow<List<SupersetMemberRow>>

    @Query("SELECT * FROM superset WHERE id = :id")
    abstract suspend fun getById(id: Long): SupersetEntity?

    /** Every set of [date], in no particular order. */
    @Query("SELECT * FROM workout_set WHERE date = :date")
    abstract suspend fun getDaySets(date: LocalDate): List<WorkoutSetEntity>

    @Insert
    abstract suspend fun insertSuperset(superset: SupersetEntity): Long

    @Insert
    abstract suspend fun insertMembers(members: List<SupersetExerciseEntity>)

    /** Writes the name, colour and both options of the superset [id]; returns how many rows changed. */
    @Query(
        "UPDATE superset SET name = :name, color = :color, jump_between_exercises = :jump, " +
            "rest_after_full_round = :restAfterFullRound WHERE id = :id",
    )
    abstract suspend fun updateSettings(
        id: Long,
        name: String,
        color: Int,
        jump: Boolean,
        restAfterFullRound: Boolean,
    ): Int

    @Query("DELETE FROM superset_exercise WHERE superset_id = :supersetId AND exercise_id = :exerciseId")
    abstract suspend fun deleteMember(
        supersetId: Long,
        exerciseId: Long,
    ): Int

    /** Deletes the superset [id]; its member rows go with it through the foreign key. */
    @Query("DELETE FROM superset WHERE id = :id")
    abstract suspend fun deleteSuperset(id: Long): Int

    /** Writes only the exercise position of the sets of [exerciseId] on [date]. */
    @Query("UPDATE workout_set SET exercise_position = :position WHERE date = :date AND exercise_id = :exerciseId")
    abstract suspend fun setExercisePosition(
        date: LocalDate,
        exerciseId: Long,
        position: Int,
    )

    private suspend fun supersetsOn(date: LocalDate): List<Superset> = getRowsOn(date).toSupersets()

    private suspend fun find(id: Long): Superset? {
        val date = getById(id)?.date ?: return null
        return supersetsOn(date).firstOrNull { it.id == id }
    }

    /** Stores [order] for [date] (positions of the exercises whose place changes only). */
    private suspend fun storeOrder(
        date: LocalDate,
        sets: List<WorkoutSetEntity>,
        order: List<Long>,
    ) = storeDayOrder(sets, order) { exerciseId, position -> setExercisePosition(date, exerciseId, position) }

    /** See `SupersetRepository.createSuperset`. */
    @Transaction
    open suspend fun create(
        date: LocalDate,
        exerciseIds: List<Long>,
        settings: SupersetSettings,
    ): SupersetWriteResult {
        val sets = getDaySets(date)
        val order = dayOrder(sets)
        val existing = supersetsOn(date)
        val allowed = SupersetRules.selection(exerciseIds, order, existing) == SupersetSelection.Create
        if (!allowed || !SupersetRules.isValid(settings)) return SupersetWriteResult.Refused
        val stored = SupersetRules.normalized(settings)
        val id =
            insertSuperset(
                SupersetEntity(
                    date = date,
                    name = stored.name,
                    color = stored.color,
                    jumpBetweenExercises = stored.jumpBetweenExercises,
                    restAfterFullRound = stored.restAfterFullRound,
                ),
            )
        val members = exerciseIds.distinct()
        insertMembers(members.map { SupersetExerciseEntity(id, date, it) })
        storeOrder(date, sets, SupersetOrder.grouped(order, existing.map { it.exerciseIds } + listOf(members)))
        return SupersetWriteResult.Done(id)
    }

    /** See `SupersetRepository.addToSuperset`. */
    @Transaction
    open suspend fun add(
        id: Long,
        exerciseIds: List<Long>,
    ): SupersetWriteResult {
        val superset = find(id) ?: return SupersetWriteResult.Refused
        val date = superset.date
        val sets = getDaySets(date)
        val order = dayOrder(sets)
        val existing = supersetsOn(date)
        val added = exerciseIds.distinct()
        // Refused when the exercises cannot join it as the day is now.
        val selection = SupersetRules.selection(superset.exerciseIds + added, order, existing)
        val canJoin = selection == SupersetSelection.AddTo(id, added)
        return if (!canJoin) {
            SupersetWriteResult.Refused
        } else {
            insertMembers(added.map { SupersetExerciseEntity(id, date, it) })
            // The added exercises follow the superset's members, in their relative order.
            val withoutAdded = order.filter { it !in added }.toMutableList()
            withoutAdded.addAll(withoutAdded.indexOf(superset.exerciseIds.last()) + 1, order.filter { it in added })
            val groups = existing.map { if (it.id == id) it.exerciseIds + added else it.exerciseIds }
            storeOrder(date, sets, SupersetOrder.grouped(withoutAdded, groups))
            SupersetWriteResult.Done(id)
        }
    }

    /** See `SupersetRepository.updateSuperset`. */
    @Transaction
    open suspend fun update(
        id: Long,
        settings: SupersetSettings,
    ): SupersetWriteResult {
        val current = getById(id)
        if (current == null || !SupersetRules.isValid(settings, current.color)) return SupersetWriteResult.Refused
        val stored = SupersetRules.normalized(settings)
        updateSettings(id, stored.name, stored.color, stored.jumpBetweenExercises, stored.restAfterFullRound)
        return SupersetWriteResult.Done(id)
    }

    /** See `SupersetRepository.removeFromSuperset`. */
    @Transaction
    open suspend fun remove(
        id: Long,
        exerciseId: Long,
    ): SupersetWriteResult {
        val superset = find(id)
        if (superset == null || exerciseId !in superset.exerciseIds) return SupersetWriteResult.Refused
        val date = superset.date
        val sets = getDaySets(date)
        val others = supersetsOn(date).filter { it.id != id }.map { it.exerciseIds }
        val order = SupersetOrder.afterLeaving(dayOrder(sets), others, superset.exerciseIds, exerciseId)
        check(deleteMember(id, exerciseId) == 1) { "Member $exerciseId of superset $id not removed" }
        storeOrder(date, sets, order)
        // With fewer than two members left the trigger has dissolved it.
        return SupersetWriteResult.Done(getById(id)?.id)
    }

    /** See `SupersetRepository.dissolveSuperset`. */
    @Transaction
    open suspend fun dissolve(id: Long): SupersetWriteResult =
        if (deleteSuperset(id) == 1) SupersetWriteResult.Done(null) else SupersetWriteResult.Refused
}
