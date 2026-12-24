package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import io.github.tobinstultiens.setsmith.core.data.db.entity.RoutineDayEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.RoutineEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.RoutineExerciseEntity
import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetRules
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedExercise
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedSuperset
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineNameTakenException
import kotlinx.coroutines.flow.Flow

/** A routine with its number of days, as the routine list shows it. */
internal data class RoutineSummaryRow(
    val id: Long,
    val name: String,
    val notes: String,
    val dayCount: Int,
)

/** A day with its number of exercises, as the routine screen shows it. */
internal data class RoutineDaySummaryRow(
    val id: Long,
    val routineId: Long,
    val name: String,
    val position: Int,
    val exerciseCount: Int,
)

/** What a routine holds: its days and the exercises in them, counted at one moment. */
internal data class RoutineContentsRow(
    val dayCount: Int,
    val exerciseCount: Int,
)

/**
 * Routines, their days and the exercises of the days (RTN-01), and the predefined sets (RTN-02) and the days'
 * supersets (RTN-03) those writes carry along (a copy, "Add from workout"). The writes the app makes each run in one
 * write transaction; Room runs write transactions one at a time, so what such a method reads cannot change before it
 * writes. Deleting a routine deletes its days, deleting a day deletes its exercises and supersets, deleting a routine
 * exercise deletes its predefined sets and its superset membership, and deleting an exercise from the database
 * deletes its rows here, all through the foreign keys; a superset left with fewer than two members, and the
 * membership of an exercise moved to another day, are removed by the triggers of `Migration11To12`.
 */
@Dao
internal interface RoutineDao :
    PredefinedSetPlanDao,
    RoutineSupersetDao {
    // Reads.

    @Query(
        """
        SELECT id, name, notes, (SELECT COUNT(*) FROM routine_day WHERE routine_id = routine.id) AS dayCount
        FROM routine ORDER BY name COLLATE NOCASE, id
        """,
    )
    fun observeSummaries(): Flow<List<RoutineSummaryRow>>

    @Query("SELECT * FROM routine WHERE id = :id")
    fun observeRoutine(id: Long): Flow<RoutineEntity?>

    @Query("SELECT * FROM routine WHERE id = :id")
    suspend fun getRoutine(id: Long): RoutineEntity?

    @Query("SELECT name FROM routine WHERE id != :id")
    suspend fun namesExcept(id: Long): List<String>

    @Query(
        """
        SELECT id, routine_id AS routineId, name, position,
            (SELECT COUNT(*) FROM routine_exercise WHERE routine_day_id = routine_day.id) AS exerciseCount
        FROM routine_day WHERE routine_id = :routineId ORDER BY position, id
        """,
    )
    fun observeDaySummaries(routineId: Long): Flow<List<RoutineDaySummaryRow>>

    @Query("SELECT * FROM routine_day WHERE id = :id")
    fun observeDay(id: Long): Flow<RoutineDayEntity?>

    @Query("SELECT * FROM routine_day WHERE id = :id")
    suspend fun getDay(id: Long): RoutineDayEntity?

    @Query("SELECT * FROM routine_day WHERE routine_id = :routineId ORDER BY position, id")
    suspend fun daysOf(routineId: Long): List<RoutineDayEntity>

    @Query("SELECT * FROM routine_exercise WHERE routine_day_id = :dayId ORDER BY position, id")
    fun observeDayExercises(dayId: Long): Flow<List<RoutineExerciseEntity>>

    @Query("SELECT * FROM routine_exercise WHERE routine_day_id = :dayId ORDER BY position, id")
    suspend fun exercisesOf(dayId: Long): List<RoutineExerciseEntity>

    @Query("SELECT * FROM routine_exercise WHERE id = :id")
    suspend fun getDayExercise(id: Long): RoutineExerciseEntity?

    @Query("SELECT * FROM routine_exercise WHERE id = :id")
    fun observeDayExercise(id: Long): Flow<RoutineExerciseEntity?>

    @Query("SELECT MAX(position) FROM routine_day WHERE routine_id = :routineId")
    suspend fun lastDayPosition(routineId: Long): Int?

    @Query("SELECT MAX(position) FROM routine_exercise WHERE routine_day_id = :dayId")
    suspend fun lastExercisePosition(dayId: Long): Int?

    @Query("SELECT EXISTS(SELECT 1 FROM exercise WHERE id = :exerciseId)")
    suspend fun exerciseExists(exerciseId: Long): Boolean

    /**
     * How many days the routine [id] has and how many exercises are in them, in one statement so both numbers
     * describe the same moment; null if there is no such routine.
     */
    @Query(
        """
        SELECT
            (SELECT COUNT(*) FROM routine_day WHERE routine_id = :id) AS dayCount,
            (SELECT COUNT(*) FROM routine_exercise
                WHERE routine_day_id IN (SELECT id FROM routine_day WHERE routine_id = :id)) AS exerciseCount
        FROM routine WHERE id = :id
        """,
    )
    suspend fun contentsOf(id: Long): RoutineContentsRow?

    /** The number of exercises of the day [id], or null if there is no such day. */
    @Query("SELECT (SELECT COUNT(*) FROM routine_exercise WHERE routine_day_id = :id) FROM routine_day WHERE id = :id")
    suspend fun exerciseCountOf(id: Long): Int?

    // Single statements; the app calls the transactions below.

    @Insert
    suspend fun insertRoutine(routine: RoutineEntity): Long

    @Insert
    suspend fun insertDay(day: RoutineDayEntity): Long

    @Insert
    suspend fun insertDayExercise(entry: RoutineExerciseEntity): Long

    @Query("UPDATE routine SET name = :name, notes = :notes WHERE id = :id")
    suspend fun setNameAndNotes(
        id: Long,
        name: String,
        notes: String,
    ): Int

    @Query("UPDATE routine_day SET name = :name WHERE id = :id")
    suspend fun setDayName(
        id: Long,
        name: String,
    ): Int

    @Query("UPDATE routine_day SET position = :position WHERE id = :id")
    suspend fun setDayPosition(
        id: Long,
        position: Int,
    )

    @Query("UPDATE routine_exercise SET position = :position WHERE id = :id")
    suspend fun setExercisePosition(
        id: Long,
        position: Int,
    )

    @Query("UPDATE routine_exercise SET routine_day_id = :dayId, position = :position WHERE id = :id")
    suspend fun setExerciseDay(
        id: Long,
        dayId: Long,
        position: Int,
    )

    /** Also deletes the routine's days and their exercises, through the foreign keys. */
    @Query("DELETE FROM routine WHERE id = :id")
    suspend fun deleteRoutineById(id: Long)

    /** Also deletes the day's exercises, through the foreign key. */
    @Query("DELETE FROM routine_day WHERE id = :id")
    suspend fun deleteDayById(id: Long)

    @Query("DELETE FROM routine_exercise WHERE id = :id")
    suspend fun deleteDayExercise(id: Long)

    // Transactions.

    /**
     * Stores [routine] and returns its id, unless another routine has the same name ignoring case. Ids start at 1,
     * so `namesExcept(0)` is every name.
     *
     * @throws RoutineNameTakenException if the name is taken; nothing is stored.
     */
    @Transaction
    suspend fun insertIfNameFree(routine: RoutineEntity): Long {
        if (RoutineRules.isNameTaken(routine.name, namesExcept(id = 0))) throw RoutineNameTakenException(routine.name)
        return insertRoutine(routine.copy(id = 0))
    }

    /**
     * Gives the routine [id] a new [name] and [notes], unless another routine has the same name ignoring case.
     * Returns false if there is no such routine.
     *
     * @throws RoutineNameTakenException if the name is taken; nothing is changed.
     */
    @Transaction
    suspend fun updateIfNameFree(
        id: Long,
        name: String,
        notes: String,
    ): Boolean {
        if (getRoutine(id) == null) return false
        if (RoutineRules.isNameTaken(name, namesExcept(id))) throw RoutineNameTakenException(name)
        return setNameAndNotes(id, name, notes) > 0
    }

    /**
     * Stores a copy of the routine [id] named [name] with its notes, its days, their exercises, the exercises'
     * predefined sets and the days' supersets in the same order, and returns its id; null if there is no such routine.
     *
     * @throws RoutineNameTakenException if a routine named [name] exists, ignoring case; nothing is stored.
     */
    @Transaction
    suspend fun copy(
        id: Long,
        name: String,
    ): Long? {
        val original = getRoutine(id) ?: return null
        val copyId = insertIfNameFree(original.copy(name = name))
        for (day in daysOf(id)) insertDayCopy(day, routineId = copyId, position = day.position)
        return copyId
    }

    /**
     * Stores a copy of the day [id] with its exercises, their predefined sets and its supersets after the days of
     * the routine [routineId], and returns the copy's id; null if there is no such day or no such routine.
     */
    @Transaction
    suspend fun copyDayToEnd(
        id: Long,
        routineId: Long,
    ): Long? {
        val day = getDay(id)
        if (day == null || getRoutine(routineId) == null) return null
        return insertDayCopy(day, routineId, nextDayPosition(routineId))
    }

    /**
     * Deletes the routine [id], and through the foreign keys its days and their exercises, if it holds exactly
     * [confirmed]. Returns what it held when this ran; null if there is no such routine.
     */
    @Transaction
    suspend fun deleteIfContentsAre(
        id: Long,
        confirmed: RoutineContentsRow,
    ): RoutineContentsRow? {
        val current = contentsOf(id)
        if (current == confirmed) deleteRoutineById(id)
        return current
    }

    /** Stores a day named [name] after the routine's other days and returns its id; null if there is no such routine. */
    @Transaction
    suspend fun insertDayAtEnd(
        routineId: Long,
        name: String,
    ): Long? {
        if (getRoutine(routineId) == null) return null
        return insertDay(RoutineDayEntity(routineId = routineId, name = name, position = nextDayPosition(routineId)))
    }

    /** Gives the days of the routine positions 0, 1, 2, ... in the order [ListOrdering.reconcile] makes of [ids]. */
    @Transaction
    suspend fun reorderDays(
        routineId: Long,
        ids: List<Long>,
    ) {
        val stored = daysOf(routineId)
        val order = ListOrdering.reconcile(ids, stored.map { it.id })
        val positions = stored.associate { it.id to it.position }
        order.forEachIndexed { index, id -> if (positions[id] != index) setDayPosition(id, index) }
    }

    /** Deletes the day [id] with its exercises if it has [confirmedCount] of them; returns the count it had, or null. */
    @Transaction
    suspend fun deleteDayIfCountIs(
        id: Long,
        confirmedCount: Int,
    ): Int? {
        val current = exerciseCountOf(id)
        if (current == confirmedCount) deleteDayById(id)
        return current
    }

    /**
     * Adds [exerciseIds] in order after the day's exercises, skipping ids of exercises that do not exist. False if
     * there is no such day.
     */
    @Transaction
    suspend fun appendExercises(
        dayId: Long,
        exerciseIds: List<Long>,
    ): Boolean {
        if (getDay(dayId) == null) return false
        var position = nextExercisePosition(dayId)
        for (exerciseId in exerciseIds) {
            if (exerciseExists(exerciseId)) {
                insertDayExercise(RoutineExerciseEntity(dayId = dayId, exerciseId = exerciseId, position = position++))
            }
        }
        return true
    }

    /**
     * Adds [exercises] in order after the day's exercises, each with its predefined sets in order (positions 0, 1,
     * ...), skipping exercises that do not exist with their sets, and stores each of [supersets] whose added members
     * (indexes into [exercises]) are at least [SupersetRules.MIN_EXERCISES], keeping its members together
     * ([SupersetOrder.grouped]). False if there is no such day.
     */
    @Transaction
    suspend fun appendPlannedExercises(
        dayId: Long,
        exercises: List<PlannedExercise>,
        supersets: List<PlannedSuperset>,
    ): Boolean {
        if (getDay(dayId) == null) return false
        var position = nextExercisePosition(dayId)
        val added = mutableMapOf<Int, Long>()
        exercises.forEachIndexed { index, planned ->
            if (exerciseExists(planned.exerciseId)) {
                val entryId =
                    insertDayExercise(
                        RoutineExerciseEntity(dayId = dayId, exerciseId = planned.exerciseId, position = position++),
                    )
                added[index] = entryId
                planned.sets.forEachIndexed { number, values -> insertPredefinedSet(values.toEntity(entryId, number)) }
            }
        }
        val made =
            supersets.mapNotNull { planned ->
                val members = planned.exerciseIndexes.mapNotNull(added::get).distinct()
                members
                    .takeIf { it.size >= SupersetRules.MIN_EXERCISES && SupersetRules.isValid(planned.settings) }
                    ?.also { insertRoutineSupersetWith(dayId, it, planned.settings) }
            }
        if (made.isNotEmpty()) {
            val groups = routineSupersetsOf(dayId).map { it.routineExerciseIds }
            storeRoutineDayOrder(dayId, SupersetOrder.grouped(routineExerciseOrder(dayId), groups))
        }
        return true
    }

    /**
     * Gives the day's exercises positions 0, 1, 2, ... in the order [SupersetOrder.reconcile] makes of [ids]: the
     * stored order where [ids] differs from it, each superset kept together.
     */
    @Transaction
    suspend fun reorderExercises(
        dayId: Long,
        ids: List<Long>,
    ) {
        val stored = exercisesOf(dayId)
        val groups = routineSupersetsOf(dayId).map { it.routineExerciseIds }
        val order = SupersetOrder.reconcile(ids, stored.map { it.id }, groups)
        val positions = stored.associate { it.id to it.position }
        order.forEachIndexed { index, id -> if (positions[id] != index) setExercisePosition(id, index) }
    }

    /**
     * Moves the routine exercise [id] to the end of the day [targetDayId], if both exist and the day belongs to the
     * same routine as the exercise's day. Returns whether it is in the target day now. A moved exercise leaves its
     * superset (the trigger `routine_superset_exercise_leaves_with_moved_exercise`).
     */
    @Transaction
    suspend fun moveExercise(
        id: Long,
        targetDayId: Long,
    ): Boolean {
        val source = getDayExercise(id)?.let { getDay(it.dayId) }
        val target = getDay(targetDayId)
        val sameRoutine = source != null && target != null && target.routineId == source.routineId
        if (sameRoutine && source?.id != targetDayId) setExerciseDay(id, targetDayId, nextExercisePosition(targetDayId))
        return sameRoutine
    }

    /** Stores a copy of [day] and everything in it as a day of the routine [routineId]; called in a transaction. */
    private suspend fun insertDayCopy(
        day: RoutineDayEntity,
        routineId: Long,
        position: Int,
    ): Long {
        val dayId = insertDay(day.copy(id = 0, routineId = routineId, position = position))
        val copied = mutableMapOf<Long, Long>()
        for (entry in exercisesOf(day.id)) {
            val entryId = insertDayExercise(entry.copy(id = 0, dayId = dayId))
            copied[entry.id] = entryId
            for (set in predefinedSetsOf(entry.id)) {
                insertPredefinedSet(set.copy(id = 0, routineExerciseId = entryId))
            }
        }
        for (superset in routineSupersetsOf(day.id)) {
            insertRoutineSupersetWith(dayId, superset.routineExerciseIds.map(copied::getValue), superset.settings)
        }
        return dayId
    }

    private suspend fun nextDayPosition(routineId: Long): Int = (lastDayPosition(routineId) ?: -1) + 1

    private suspend fun nextExercisePosition(dayId: Long): Int = (lastExercisePosition(dayId) ?: -1) + 1
}
