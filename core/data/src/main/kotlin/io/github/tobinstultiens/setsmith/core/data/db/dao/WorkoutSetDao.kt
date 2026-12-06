package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import io.github.tobinstultiens.setsmith.core.data.db.StorageCodes
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutSetEntity
import io.github.tobinstultiens.setsmith.core.data.repository.toDomain
import io.github.tobinstultiens.setsmith.core.domain.calc.DoneRefusal
import io.github.tobinstultiens.setsmith.core.domain.calc.DropChainWrites
import io.github.tobinstultiens.setsmith.core.domain.calc.DropWeightRule
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseReplacement
import io.github.tobinstultiens.setsmith.core.domain.calc.PlannedSets
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutRemoval
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.EffortEdit
import io.github.tobinstultiens.setsmith.core.domain.model.SetDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.SetDoneResult
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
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
     * The done sets from [from] to [to], both included, by date and then in workout order within each date, as
     * [observeByDate]. Dates are stored as ISO text, which sorts by date. Planned sets (EFF-01) count nowhere, so
     * this read of history leaves them out.
     */
    @Query(
        """
        SELECT * FROM workout_set
        WHERE date BETWEEN :from AND :to AND is_planned = 0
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

    /** The dates with a done set (planned sets do not make a workout, EFF-01). */
    @Query("SELECT DISTINCT date FROM workout_set WHERE is_planned = 0")
    abstract suspend fun getDates(): List<LocalDate>

    /** The dates with any set, done or planned: the days that are not empty for day navigation (EFF-01). */
    @Query("SELECT DISTINCT date FROM workout_set")
    abstract suspend fun getDatesWithSets(): List<LocalDate>

    @Query("SELECT * FROM workout_set WHERE id = :id")
    abstract suspend fun getById(id: Long): WorkoutSetEntity?

    /** The first done set of the latest date before [date] on which [exerciseId] was done, or null. */
    @Query(
        """
        SELECT * FROM workout_set
        WHERE exercise_id = :exerciseId AND is_planned = 0
            AND date = (
                SELECT MAX(date) FROM workout_set
                WHERE exercise_id = :exerciseId AND date < :date AND is_planned = 0
            )
        ORDER BY set_order, id
        LIMIT 1
        """,
    )
    abstract suspend fun getFirstOfPreviousWorkout(
        exerciseId: Long,
        date: LocalDate,
    ): WorkoutSetEntity?

    /** The last done set of the latest date on which [exerciseId] was done, or null. */
    @Query(
        """
        SELECT * FROM workout_set
        WHERE exercise_id = :exerciseId AND is_planned = 0
        ORDER BY date DESC, set_order DESC, id DESC
        LIMIT 1
        """,
    )
    abstract suspend fun getLatest(exerciseId: Long): WorkoutSetEntity?

    /**
     * The done sets of the [limit] latest dates before [before] on which [exerciseId] has done sets, newest date first
     * and in set order within a date. The inner query walks the (exercise_id, date) index, so a page costs the same
     * however much history lies behind it. Planned sets (EFF-01) are not history.
     */
    @Query(
        """
        SELECT * FROM workout_set
        WHERE exercise_id = :exerciseId
            AND is_planned = 0
            AND date < :before
            AND date >= (
                SELECT MIN(page_date) FROM (
                    SELECT DISTINCT date AS page_date FROM workout_set
                    WHERE exercise_id = :exerciseId AND date < :before AND is_planned = 0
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
     * [setIds] and the sets stored now, with every set's drops kept directly after it ([DropChainWrites.reorder]).
     * Only set orders that change are written.
     */
    @Transaction
    open suspend fun reorderSets(
        date: LocalDate,
        exerciseId: Long,
        setIds: List<Long>,
    ) {
        val stored = getByDateAndExercise(date, exerciseId)
        // A set moves with its drops and never lands between a set and its drops (EFF-01).
        val chained = DropChainWrites.reorder(setIds, stored.map { it.toDomain() })
        val orders = WorkoutOrder.renumbered(chained, stored.map { it.id })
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

    @Query("DELETE FROM workout_set WHERE id IN (:ids)")
    abstract suspend fun deleteByIds(ids: List<Long>)

    /** Writes only the effort of the set [id] (EFF-01). */
    @Query("UPDATE workout_set SET effort = :effort WHERE id = :id")
    abstract suspend fun updateEffort(
        id: Long,
        effort: Int?,
    )

    /** Writes only the weight of the set [id]. */
    @Query("UPDATE workout_set SET weight_kg = :weightKg WHERE id = :id")
    abstract suspend fun updateWeight(
        id: Long,
        weightKg: Double,
    )

    /** Makes the set [id] done (EFF-01): only the planned flag changes. */
    @Query("UPDATE workout_set SET is_planned = 0 WHERE id = :id")
    abstract suspend fun setDone(id: Long)

    /**
     * Deletes the set [id] with its drops ([DropChainWrites.deletion]) in one transaction and returns what that
     * removed; the remaining sets keep their order.
     */
    @Transaction
    open suspend fun deleteChain(id: Long): SetDeletion {
        val set = getById(id) ?: return SetDeletion.Nothing
        val day = getByDateAndExercise(set.date, set.exerciseId).map { it.toDomain() }
        val ids = DropChainWrites.deletion(id, day)
        ids.chunked(MAX_IDS_PER_STATEMENT).forEach { deleteByIds(it) }
        return SetDeletion(deleted = true, drops = ids.size - 1)
    }

    /**
     * Stores [drop] as a drop of the set [parentId] where [DropChainWrites.dropPlacement] puts it, renumbering the
     * sets after it, in one transaction; null (nothing written) when there is no such set or it is a drop.
     */
    @Transaction
    open suspend fun insertDrop(
        parentId: Long,
        drop: WorkoutSetEntity,
    ): WorkoutSetEntity? {
        val parent = getById(parentId) ?: return null
        val day = getByDateAndExercise(parent.date, parent.exerciseId)
        val placement = DropChainWrites.dropPlacement(parentId, day.map { it.toDomain() })
        if (placement != null) {
            for ((id, order) in placement.renumbered) setOrder(id, order)
        }
        val placed =
            placement?.let {
                drop.copy(
                    id = 0,
                    exerciseId = parent.exerciseId,
                    date = parent.date,
                    order = it.order,
                    exercisePosition = parent.exercisePosition,
                    setType = StorageCodes.of(SetType.DROP),
                    parentSetId = parent.id,
                    isCompleted = false,
                    isPersonalRecord = false,
                    isPlanned = false,
                    effort = null,
                )
            }
        return placed?.copy(id = insert(placed))
    }

    /**
     * Stores [set] after the sets of its exercise on its date ([insertAtEnd]) and [drops] directly after it as its
     * drops, in the order given, in one transaction. Returns the stored set.
     */
    @Transaction
    open suspend fun insertWithDrops(
        set: WorkoutSetEntity,
        drops: List<WorkoutSetEntity>,
    ): WorkoutSetEntity {
        val head = insertAtEnd(set)
        drops.forEachIndexed { index, drop ->
            insert(
                drop.copy(
                    id = 0,
                    exerciseId = head.exerciseId,
                    date = head.date,
                    order = head.order + index + 1,
                    exercisePosition = head.exercisePosition,
                    setType = StorageCodes.of(SetType.DROP),
                    parentSetId = head.id,
                    isCompleted = false,
                    isPersonalRecord = false,
                    isPlanned = head.isPlanned,
                    effort = null,
                ),
            )
        }
        return head
    }

    /**
     * Makes the planned set [id] done with [values] and [effort] (EFF-01, [PlannedSets.doneRefusal], [writeEffort]),
     * gives its drops that are still planned the weight [dropWeight] gives for their percentage of the new weight
     * ([PlannedSets.dropWeightsAfterDone]) and rebuilds the record marks of its exercise with [records], in one
     * transaction.
     */
    @Transaction
    open suspend fun markDone(
        id: Long,
        values: SetValues,
        effort: EffortEdit,
        dropWeight: DropWeightRule,
        records: RecordRule,
    ): SetDoneResult {
        val set = getById(id)
        val day = set?.let { getByDateAndExercise(it.date, it.exerciseId).map { row -> row.toDomain() } }.orEmpty()
        // Without the set the day is empty, so the refusal is NOT_FOUND.
        val refusal = PlannedSets.doneRefusal(id, day)
        if (set == null || refusal != null) return SetDoneResult.Refused(refusal ?: DoneRefusal.NOT_FOUND)
        updateValues(
            id = id,
            weightKg = values.weightKg,
            reps = values.reps,
            distanceMetres = values.distanceMetres,
            distanceUnit = StorageCodes.of(values.distanceUnit),
            durationSeconds = values.durationSeconds,
        )
        writeEffort(set, effort)
        setDone(id)
        val weights = PlannedSets.dropWeightsAfterDone(set.toDomain(), values.weightKg, day, dropWeight)
        for ((dropId, weightKg) in weights) updateWeight(dropId, weightKg)
        rebuildMarks(set.exerciseId, records)
        return SetDoneResult.Done(checkNotNull(getById(id)).toDomain(), weights.size)
    }

    /**
     * Writes the values of [set] over the stored set with its id ([updateValues]) and [effort] ([writeEffort]) in one
     * transaction, so an effort is never written without its values or the other way round (EFF-01, `UpdateSetUseCase`).
     * Does nothing if there is no such set.
     */
    @Transaction
    open suspend fun updateValuesAndEffort(
        set: WorkoutSetEntity,
        effort: EffortEdit,
    ) {
        val stored = getById(set.id) ?: return
        updateValues(
            id = set.id,
            weightKg = set.weightKg,
            reps = set.reps,
            distanceMetres = set.distanceMetres,
            distanceUnit = set.distanceUnit,
            durationSeconds = set.durationSeconds,
        )
        writeEffort(stored, effort)
    }

    /** With [EffortEdit.To], writes the effort of the [stored] set: none if it is a drop ([Effort.forSet]). */
    private suspend fun writeEffort(
        stored: WorkoutSetEntity,
        effort: EffortEdit,
    ) {
        if (effort is EffortEdit.To) {
            updateEffort(stored.id, Effort.forSet(StorageCodes.setType(stored.setType), effort.effort)?.value)
        }
    }

    /**
     * Deletes every planned set of [date] ([PlannedSets.removal]) in one transaction and returns how many sets that
     * was, a set with its drops once ([PlannedSets.plannedCount]).
     */
    @Transaction
    open suspend fun deletePlanned(date: LocalDate): Int {
        val day = getByDate(date).map { it.toDomain() }
        PlannedSets.removal(day).chunked(MAX_IDS_PER_STATEMENT).forEach { deleteByIds(it) }
        return PlannedSets.plannedCount(day)
    }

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
     * [comments] and its date lies in the same dates. A covered set is deleted if it is done, with every drop of a
     * deleted set ([DELETED_S], `HistoryCoverage.deletedSets`); planned sets stay (EFF-01). A day is emptied if the
     * delete leaves it without any set, so a day that keeps planned sets is not. The sets are counted as sets are
     * counted everywhere (`SetCounting`): done sets, a set with its drops once ([COUNTED_S]); the sets with a comment
     * are all deleted rows that have one, a planned drop under a deleted set included (EFF-04).
     */
    @Query(
        """
        SELECT
            (SELECT COUNT(*) FROM workout_set AS s WHERE $COVERS_S AND $COUNTED_S) AS sets,
            (SELECT COUNT(*) FROM workout_set AS s WHERE $DELETED_S AND s.comment != '')
                AS setsWithComments,
            (SELECT COUNT(DISTINCT s.date) FROM workout_set AS s
                WHERE $DELETED_S
                    AND NOT EXISTS (SELECT 1 FROM workout_set AS o WHERE o.date = s.date AND NOT ($DELETED_O))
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
            (SELECT COUNT(*) FROM workout_set AS s WHERE $COVERS_S AND $COUNTED_S) AS sets,
            (SELECT COUNT(*) FROM workout_set AS s WHERE $DELETED_S AND s.comment != '')
                AS setsWithComments,
            (SELECT COUNT(DISTINCT s.date) FROM workout_set AS s
                WHERE $DELETED_S
                    AND NOT EXISTS (SELECT 1 FROM workout_set AS o WHERE o.date = s.date AND NOT ($DELETED_O))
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

    /** How many rows [deleteHistorySets] deletes with these filters: the done sets and the drops of done sets. */
    @Query("SELECT COUNT(*) FROM workout_set AS s WHERE $DELETED_S")
    abstract suspend fun historyRows(
        from: LocalDate?,
        to: LocalDate?,
        exerciseId: Long?,
    ): Int

    /**
     * Deletes the sets [historyCounts] counts ([DELETED_S]), with their comments, ticks and marks (all columns of the
     * row); the planned sets of the range stay.
     */
    @Query("DELETE FROM workout_set WHERE id IN (SELECT s.id FROM workout_set AS s WHERE $DELETED_S)")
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
        val rows = historyRows(from, to, exerciseId)
        val sets = deleteHistorySets(from, to, exerciseId)
        val removedComments = deleteHistoryComments(from, to, comments)
        val removedTimes = deleteHistoryTimes(from, to, comments)
        // The statements delete what the count counted; anything else would be a mistake in the SQL, and the whole
        // transaction is undone rather than leaving a different delete than the one confirmed.
        check(
            sets == rows && removedComments == current.workoutComments && removedTimes == current.workoutTimes,
        ) {
            "Deleted $sets of $rows sets, $removedComments comments and $removedTimes times, counted $current"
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

        /**
         * Whether the covered set `s` counts as a set (EFF-01, `SetCounting.count`): it is done, and it is not a drop of
         * a set that is not a drop itself (a chain counts once). A drop's set is of its exercise and date, so it is
         * covered exactly when the drop is.
         */
        const val COUNTED_S =
            "s.is_planned = 0 AND NOT (s.set_type = 'DROP' AND EXISTS " +
                "(SELECT 1 FROM workout_set AS p WHERE p.id = s.parent_set_id AND p.set_type != 'DROP'))"

        /**
         * Whether a history delete deletes the set `s` (`HistoryCoverage.deletedSets`): it is covered, and done or a
         * drop of a done set that is not a drop itself (a chain goes whole). Planned sets otherwise stay (EFF-01).
         */
        const val DELETED_S =
            "($COVERS_S AND (s.is_planned = 0 OR (s.set_type = 'DROP' AND EXISTS (SELECT 1 FROM workout_set AS p " +
                "WHERE p.id = s.parent_set_id AND p.is_planned = 0 AND p.set_type != 'DROP'))))"

        /** [DELETED_S] for the set `o`. */
        const val DELETED_O =
            "($COVERS_O AND (o.is_planned = 0 OR (o.set_type = 'DROP' AND EXISTS (SELECT 1 FROM workout_set AS q " +
                "WHERE q.id = o.parent_set_id AND q.is_planned = 0 AND q.set_type != 'DROP'))))"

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
