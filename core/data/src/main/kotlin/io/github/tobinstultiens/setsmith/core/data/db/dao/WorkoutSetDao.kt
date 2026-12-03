package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import io.github.tobinstultiens.setsmith.core.data.db.StorageCodes
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutSetEntity
import io.github.tobinstultiens.setsmith.core.data.repository.toDomain
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseReplacement
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutRemoval
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseRemoval
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** How many ids go into one `IN (...)` list, well under SQLite's limit on variables. */
private const val MAX_IDS_PER_STATEMENT = 500

@Dao
internal abstract class WorkoutSetDao {
    /**
     * The sets of [date] in workout order (`WorkoutOrder`): exercises by their position in the day, equal positions
     * in the order they were first logged that day (lowest set id), then each exercise's sets by their order.
     */
    @Query(
        """
        SELECT * FROM workout_set
        WHERE date = :date
        ORDER BY
            exercise_position,
            (SELECT MIN(earliest.id) FROM workout_set AS earliest
             WHERE earliest.date = workout_set.date AND earliest.exercise_id = workout_set.exercise_id),
            set_order,
            id
        """,
    )
    abstract fun observeByDate(date: LocalDate): Flow<List<WorkoutSetEntity>>

    @Query("SELECT * FROM workout_set WHERE date = :date AND exercise_id = :exerciseId ORDER BY set_order, id")
    abstract fun observeByDateAndExercise(
        date: LocalDate,
        exerciseId: Long,
    ): Flow<List<WorkoutSetEntity>>

    /**
     * The sets from [from] to [to], both included, by date and then in workout order within each date, as
     * [observeByDate]. Dates are stored as ISO text, which sorts by date.
     */
    @Query(
        """
        SELECT * FROM workout_set
        WHERE date BETWEEN :from AND :to
        ORDER BY
            date,
            exercise_position,
            (SELECT MIN(earliest.id) FROM workout_set AS earliest
             WHERE earliest.date = workout_set.date AND earliest.exercise_id = workout_set.exercise_id),
            set_order,
            id
        """,
    )
    abstract fun observeBetween(
        from: LocalDate,
        to: LocalDate,
    ): Flow<List<WorkoutSetEntity>>

    @Query("SELECT DISTINCT date FROM workout_set")
    abstract suspend fun getDates(): List<LocalDate>

    @Query("SELECT * FROM workout_set WHERE id = :id")
    abstract suspend fun getById(id: Long): WorkoutSetEntity?

    /** The first set of the latest date before [date] on which [exerciseId] was logged, or null. */
    @Query(
        """
        SELECT * FROM workout_set
        WHERE exercise_id = :exerciseId
            AND date = (SELECT MAX(date) FROM workout_set WHERE exercise_id = :exerciseId AND date < :date)
        ORDER BY set_order, id
        LIMIT 1
        """,
    )
    abstract suspend fun getFirstOfPreviousWorkout(
        exerciseId: Long,
        date: LocalDate,
    ): WorkoutSetEntity?

    /** The last set of the latest date on which [exerciseId] was logged, or null. */
    @Query(
        """
        SELECT * FROM workout_set
        WHERE exercise_id = :exerciseId
        ORDER BY date DESC, set_order DESC, id DESC
        LIMIT 1
        """,
    )
    abstract suspend fun getLatest(exerciseId: Long): WorkoutSetEntity?

    /**
     * The sets of the [limit] latest dates before [before] on which [exerciseId] has sets, newest date first and in
     * set order within a date. The inner query walks the (exercise_id, date) index, so a page costs the same however
     * much history lies behind it.
     */
    @Query(
        """
        SELECT * FROM workout_set
        WHERE exercise_id = :exerciseId
            AND date < :before
            AND date >= (
                SELECT MIN(page_date) FROM (
                    SELECT DISTINCT date AS page_date FROM workout_set
                    WHERE exercise_id = :exerciseId AND date < :before
                    ORDER BY date DESC
                    LIMIT :limit
                )
            )
        ORDER BY date DESC, set_order, id
        """,
    )
    abstract suspend fun getHistoryPage(
        exerciseId: Long,
        before: LocalDate,
        limit: Int,
    ): List<WorkoutSetEntity>

    @Query("SELECT MAX(set_order) FROM workout_set WHERE exercise_id = :exerciseId AND date = :date")
    abstract suspend fun lastOrder(
        exerciseId: Long,
        date: LocalDate,
    ): Int?

    /** Every set of [date], in no particular order. */
    @Query("SELECT * FROM workout_set WHERE date = :date")
    abstract suspend fun getByDate(date: LocalDate): List<WorkoutSetEntity>

    @Query("SELECT * FROM workout_set WHERE date = :date AND exercise_id = :exerciseId ORDER BY set_order, id")
    abstract suspend fun getByDateAndExercise(
        date: LocalDate,
        exerciseId: Long,
    ): List<WorkoutSetEntity>

    @Insert
    abstract suspend fun insert(set: WorkoutSetEntity): Long

    /**
     * Stores [set] after the existing sets of its exercise on its date and returns it as stored. Its exercise keeps
     * its place in the day, or goes to the end of the day with its first set there
     * (`WorkoutOrder.positionForNewSet`). Reading the day and inserting happen in one write transaction, so two
     * sets added at the same time never get the same position.
     */
    @Transaction
    open suspend fun insertAtEnd(set: WorkoutSetEntity): WorkoutSetEntity {
        val day = getByDate(set.date).map { it.toDomain() }
        val positioned =
            set.copy(
                id = 0,
                order = (lastOrder(set.exerciseId, set.date) ?: 0) + 1,
                exercisePosition = WorkoutOrder.positionForNewSet(day, set.exerciseId),
            )
        return positioned.copy(id = insert(positioned))
    }

    /** Writes only the set order of the set [id]. */
    @Query("UPDATE workout_set SET set_order = :order WHERE id = :id")
    abstract suspend fun setOrder(
        id: Long,
        order: Int,
    )

    /** Writes only the exercise position of the sets of [exerciseId] on [date]. */
    @Query("UPDATE workout_set SET exercise_position = :position WHERE date = :date AND exercise_id = :exerciseId")
    abstract suspend fun setExercisePosition(
        date: LocalDate,
        exerciseId: Long,
        position: Int,
    )

    /** Gives the set [id] to the exercise [exerciseId] at [order] and [position]; nothing else of it changes. */
    @Query(
        "UPDATE workout_set SET exercise_id = :exerciseId, set_order = :order, exercise_position = :position " +
            "WHERE id = :id",
    )
    abstract suspend fun moveSet(
        id: Long,
        exerciseId: Long,
        order: Int,
        position: Int,
    )

    @Query("DELETE FROM workout_set WHERE date = :date AND exercise_id IN (:exerciseIds)")
    abstract suspend fun deleteOn(
        date: LocalDate,
        exerciseIds: List<Long>,
    )

    /**
     * Renumbers the sets of [exerciseId] on [date] 1, 2, 3, ... in the order [WorkoutOrder.renumbered] makes of
     * [setIds] and the sets stored now. Only set orders that change are written.
     */
    @Transaction
    open suspend fun reorderSets(
        date: LocalDate,
        exerciseId: Long,
        setIds: List<Long>,
    ) {
        val stored = getByDateAndExercise(date, exerciseId)
        val orders = WorkoutOrder.renumbered(setIds, stored.map { it.id })
        for (set in stored) {
            val order = orders.getValue(set.id)
            if (order != set.order) setOrder(set.id, order)
        }
    }

    /** The superset memberships of [date] (LOG-11). */
    @Query("SELECT superset_id AS supersetId, exercise_id AS exerciseId FROM superset_exercise WHERE date = :date")
    abstract suspend fun getMembershipsOn(date: LocalDate): List<SupersetMembership>

    /** Gives the superset membership of [fromExerciseId] on [date], if it has one, to [toExerciseId]. */
    @Query(
        "UPDATE superset_exercise SET exercise_id = :toExerciseId " +
            "WHERE date = :date AND exercise_id = :fromExerciseId",
    )
    abstract suspend fun replaceMember(
        date: LocalDate,
        fromExerciseId: Long,
        toExerciseId: Long,
    )

    /**
     * Gives the exercises of [date] the positions [WorkoutOrder.positions] makes of [exerciseIds] and the exercises
     * the day has now, with every superset of the day kept together ([SupersetOrder.reconcile]: a superset moves as
     * one block, its members only within it). Only positions that change are written.
     */
    @Transaction
    open suspend fun reorderExercises(
        date: LocalDate,
        exerciseIds: List<Long>,
    ) {
        val sets = getByDate(date)
        val order = SupersetOrder.reconcile(exerciseIds, dayOrder(sets), getMembershipsOn(date).toGroups())
        storeDayOrder(sets, order) { exerciseId, position -> setExercisePosition(date, exerciseId, position) }
    }

    /**
     * Moves the sets of [fromExerciseId] on [date] to [toExerciseId] as [ExerciseReplacement.moves] says and
     * returns how many moved. Reading the day and moving are one transaction.
     *
     * Supersets (LOG-11): a replacement that has no sets that day takes the replaced exercise's place, in its
     * superset too. A replacement that already has sets keeps its own place and superset; the replaced exercise then
     * leaves the day and its superset (the trigger), which dissolves when fewer than two members are left.
     */
    @Transaction
    open suspend fun moveSets(
        date: LocalDate,
        fromExerciseId: Long,
        toExerciseId: Long,
    ): Int {
        val day = getByDate(date).map { it.toDomain() }
        val moves = ExerciseReplacement.moves(day, fromExerciseId, toExerciseId)
        if (moves.isNotEmpty() && day.none { it.exerciseId == toExerciseId }) {
            replaceMember(date, fromExerciseId, toExerciseId)
        }
        for (move in moves) moveSet(move.setId, toExerciseId, move.order, move.exercisePosition)
        return moves.size
    }

    /**
     * Deletes the sets of [exerciseIds] on [date] if what that removes ([WorkoutRemoval.of]) is [confirmed].
     * Counting and deleting are one transaction, so the rows removed are the rows counted.
     */
    @Transaction
    open suspend fun deleteIfRemovalIs(
        date: LocalDate,
        exerciseIds: List<Long>,
        confirmed: WorkoutExerciseRemoval,
    ): WorkoutExerciseDeletion {
        val current = WorkoutRemoval.of(getByDate(date).map { it.toDomain() }, exerciseIds)
        if (current != confirmed) return WorkoutExerciseDeletion.Changed(current)
        exerciseIds.distinct().chunked(MAX_IDS_PER_STATEMENT).forEach { deleteOn(date, it) }
        return WorkoutExerciseDeletion.Deleted(current)
    }

    /**
     * Writes only the value columns, so an edit never puts back an exercise, place, comment or tick that another write
     * changed after the set was read (LOG-07: a replace or reorder in between).
     */
    @Query(
        """
        UPDATE workout_set
        SET weight_kg = :weightKg, reps = :reps, distance_m = :distanceMetres, distance_unit = :distanceUnit,
            duration_s = :durationSeconds
        WHERE id = :id
        """,
    )
    abstract suspend fun updateValues(
        id: Long,
        weightKg: Double,
        reps: Int,
        distanceMetres: Double,
        distanceUnit: String,
        durationSeconds: Long,
    )

    /** Writes only the comment column, so a comment edit never overwrites a value edited at the same time. */
    @Query("UPDATE workout_set SET comment = :comment WHERE id = :id")
    abstract suspend fun updateComment(
        id: Long,
        comment: String,
    )

    /** Writes only the completed flag, so ticking a set never overwrites its values or comment. */
    @Query("UPDATE workout_set SET is_completed = :isCompleted WHERE id = :id")
    abstract suspend fun updateCompleted(
        id: Long,
        isCompleted: Boolean,
    )

    @Query("DELETE FROM workout_set WHERE id = :id")
    abstract suspend fun deleteById(id: Long)

    @Query("SELECT * FROM workout_set WHERE exercise_id = :exerciseId ORDER BY date, set_order, id")
    abstract suspend fun getByExercise(exerciseId: Long): List<WorkoutSetEntity>

    /** The storage code of the type of the exercise [id], or null if there is no such exercise. */
    @Query("SELECT type FROM exercise WHERE id = :id")
    abstract suspend fun getExerciseType(id: Long): String?

    @Query("SELECT id FROM exercise")
    abstract suspend fun getExerciseIds(): List<Long>

    /** Writes only the personal record column of the sets [ids]. */
    @Query("UPDATE workout_set SET is_personal_record = :marked WHERE id IN (:ids)")
    abstract suspend fun setMarked(
        ids: List<Long>,
        marked: Boolean,
    )

    /**
     * Makes the marks of the sets of [exerciseId] what [rule] says for the type the exercise has and the sets it
     * has now, and returns how many sets changed their mark. Reading and writing are one transaction.
     */
    @Transaction
    open suspend fun rebuildMarks(
        exerciseId: Long,
        rule: RecordRule,
    ): Int {
        val type = StorageCodes.exerciseType(getExerciseType(exerciseId) ?: return 0)
        val sets = getByExercise(exerciseId)
        val wanted = rule.recordIds(type, sets.map { it.toDomain() })
        return applyRecordMarks(sets, wanted, ::setMarked)
    }

    /** [rebuildMarks] for every exercise, in one transaction. */
    @Transaction
    open suspend fun rebuildAllMarks(rule: RecordRule): Int = getExerciseIds().sumOf { rebuildMarks(it, rule) }

    /**
     * What deleting the history that `HistoryCoverage` describes with these filters removes, in one statement so
     * all five numbers describe the same moment. A set is covered if its exercise is [exerciseId] (any when null)
     * and its date lies from [from] to [to] (open on a null side); a workout comment and a workout time (LOG-10) if
     * [comments] and its date lies in the same dates. A day is emptied if it has covered sets and no set that is not
     * covered.
     */
    @Query(
        """
        SELECT
            (SELECT COUNT(*) FROM workout_set AS s WHERE $COVERS_S) AS sets,
            (SELECT COUNT(*) FROM workout_set AS s WHERE $COVERS_S AND s.comment != '') AS setsWithComments,
            (SELECT COUNT(DISTINCT s.date) FROM workout_set AS s
                WHERE $COVERS_S
                    AND NOT EXISTS (SELECT 1 FROM workout_set AS o WHERE o.date = s.date AND NOT ($COVERS_O))
            ) AS emptiedDays,
            (SELECT COUNT(*) FROM workout_comment AS c WHERE $COVERS_C) AS workoutComments,
            (SELECT COUNT(*) FROM workout_time AS c WHERE $COVERS_C) AS workoutTimes
        """,
    )
    abstract fun observeHistoryCounts(
        from: LocalDate?,
        to: LocalDate?,
        exerciseId: Long?,
        comments: Boolean,
    ): Flow<HistoryCountsRow>

    /** [observeHistoryCounts] read once. */
    @Query(
        """
        SELECT
            (SELECT COUNT(*) FROM workout_set AS s WHERE $COVERS_S) AS sets,
            (SELECT COUNT(*) FROM workout_set AS s WHERE $COVERS_S AND s.comment != '') AS setsWithComments,
            (SELECT COUNT(DISTINCT s.date) FROM workout_set AS s
                WHERE $COVERS_S
                    AND NOT EXISTS (SELECT 1 FROM workout_set AS o WHERE o.date = s.date AND NOT ($COVERS_O))
            ) AS emptiedDays,
            (SELECT COUNT(*) FROM workout_comment AS c WHERE $COVERS_C) AS workoutComments,
            (SELECT COUNT(*) FROM workout_time AS c WHERE $COVERS_C) AS workoutTimes
        """,
    )
    abstract suspend fun historyCounts(
        from: LocalDate?,
        to: LocalDate?,
        exerciseId: Long?,
        comments: Boolean,
    ): HistoryCountsRow

    /** Deletes the sets [historyCounts] counts, with their comments, ticks and marks (all columns of the row). */
    @Query(
        """
        DELETE FROM workout_set
        WHERE (:exerciseId IS NULL OR exercise_id = :exerciseId)
            AND (:from IS NULL OR date >= :from)
            AND (:to IS NULL OR date <= :to)
        """,
    )
    abstract suspend fun deleteHistorySets(
        from: LocalDate?,
        to: LocalDate?,
        exerciseId: Long?,
    ): Int

    /** Deletes the workout comments [historyCounts] counts. */
    @Query(
        """
        DELETE FROM workout_comment
        WHERE :comments AND (:from IS NULL OR date >= :from) AND (:to IS NULL OR date <= :to)
        """,
    )
    abstract suspend fun deleteHistoryComments(
        from: LocalDate?,
        to: LocalDate?,
        comments: Boolean,
    ): Int

    /** Deletes the workout times (LOG-10) [historyCounts] counts: covered exactly like the workout comments. */
    @Query(
        """
        DELETE FROM workout_time
        WHERE :comments AND (:from IS NULL OR date >= :from) AND (:to IS NULL OR date <= :to)
        """,
    )
    abstract suspend fun deleteHistoryTimes(
        from: LocalDate?,
        to: LocalDate?,
        comments: Boolean,
    ): Int

    /**
     * Deletes the history the filters describe (see [observeHistoryCounts]) if it holds exactly [confirmed], then
     * rebuilds the record marks with [rule]: of [exerciseId], or of every exercise when it is null. Counting,
     * deleting and rebuilding are one write transaction, so the rows removed are the rows counted, and a failure
     * anywhere leaves everything as it was.
     *
     * @return what the history held when this ran: equal to [confirmed] if it was deleted, different if nothing
     * was deleted because it changed.
     */
    @Transaction
    open suspend fun deleteHistoryIfCountsAre(
        from: LocalDate?,
        to: LocalDate?,
        exerciseId: Long?,
        comments: Boolean,
        confirmed: HistoryCountsRow,
        rule: RecordRule,
    ): HistoryCountsRow {
        val current = historyCounts(from, to, exerciseId, comments)
        if (current != confirmed) return current
        val sets = deleteHistorySets(from, to, exerciseId)
        val removedComments = deleteHistoryComments(from, to, comments)
        val removedTimes = deleteHistoryTimes(from, to, comments)
        // The statements delete what the count counted; anything else would be a mistake in the SQL, and the whole
        // transaction is undone rather than leaving a different delete than the one confirmed.
        check(
            sets == current.sets && removedComments == current.workoutComments && removedTimes == current.workoutTimes,
        ) {
            "Deleted $sets sets, $removedComments comments and $removedTimes times, counted $current"
        }
        if (exerciseId == null) rebuildAllMarks(rule) else rebuildMarks(exerciseId, rule)
        return current
    }

    private companion object {
        /** Whether the set `s` is covered; the parameters are those of [observeHistoryCounts]. */
        const val COVERS_S =
            "(:exerciseId IS NULL OR s.exercise_id = :exerciseId) AND (:from IS NULL OR s.date >= :from) " +
                "AND (:to IS NULL OR s.date <= :to)"

        /** [COVERS_S] for the set `o`. */
        const val COVERS_O =
            "(:exerciseId IS NULL OR o.exercise_id = :exerciseId) AND (:from IS NULL OR o.date >= :from) " +
                "AND (:to IS NULL OR o.date <= :to)"

        /** Whether the workout comment (or workout time) `c` is covered. */
        const val COVERS_C = ":comments AND (:from IS NULL OR c.date >= :from) AND (:to IS NULL OR c.date <= :to)"
    }
}

/** The numbers of a history delete (DAT-04), as one row; [workoutTimes] since LOG-10. */
internal data class HistoryCountsRow(
    val sets: Int,
    val setsWithComments: Int,
    val emptiedDays: Int,
    val workoutComments: Int,
    val workoutTimes: Int,
)
