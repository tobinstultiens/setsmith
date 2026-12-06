package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import io.github.tobinstultiens.setsmith.core.data.db.StorageCodes
import io.github.tobinstultiens.setsmith.core.data.db.entity.SupersetEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.SupersetExerciseEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutCommentEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutSetEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutTimeEntity
import io.github.tobinstultiens.setsmith.core.data.repository.toDomain
import io.github.tobinstultiens.setsmith.core.data.repository.toEntity
import io.github.tobinstultiens.setsmith.core.domain.calc.CarriedSuperset
import io.github.tobinstultiens.setsmith.core.domain.calc.DropChainWrites
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetMoveStep
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetTransfer
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutMove
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutMoveWrites
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTransfer
import io.github.tobinstultiens.setsmith.core.domain.model.CopyPick
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogRequest
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogResult
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMovePlan
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMoveResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Copying and moving a day's workout (LOG-08), with its supersets (LOG-11), "Copy superset", and logging a routine
 * day ("Log all", RTN-03, by the same copy rules). Every write is one
 * write transaction: it reads both days, checks them against what the user saw, writes, and rebuilds the record marks
 * of the exercises it added or moved sets of, so a failure anywhere leaves every table as it was. A move of the whole
 * workout takes the workout time (LOG-10) along too; a copy, and a move of part of a workout (GAP-02), never do. Which
 * rows change is decided by the domain ([WorkoutTransfer], [WorkoutMove], [WorkoutMoveWrites]); this class only reads
 * and writes them.
 */
@Dao
internal abstract class WorkoutTransferDao {
    /** The dates with a done set: a day of planned sets only (EFF-01) is never "the previous workout". */
    @Query("SELECT DISTINCT date FROM workout_set WHERE is_planned = 0")
    abstract fun observeDates(): Flow<List<LocalDate>>

    @Query("SELECT DISTINCT date FROM workout_set WHERE is_planned = 0")
    abstract suspend fun getDates(): List<LocalDate>

    /** Writes only the parent of the set [id] (EFF-01: links a stored drop to its stored set). */
    @Query("UPDATE workout_set SET parent_set_id = :parentId WHERE id = :id")
    abstract suspend fun setParent(
        id: Long,
        parentId: Long,
    )

    /** Every set of [date], in no particular order. */
    @Query("SELECT * FROM workout_set WHERE date = :date")
    abstract suspend fun getByDate(date: LocalDate): List<WorkoutSetEntity>

    @Query("SELECT * FROM workout_set WHERE id IN (:ids)")
    abstract suspend fun getByIds(ids: List<Long>): List<WorkoutSetEntity>

    @Query("SELECT comment FROM workout_comment WHERE date = :date")
    abstract suspend fun getComment(date: LocalDate): String?

    @Insert
    abstract suspend fun insert(sets: List<WorkoutSetEntity>): List<Long>

    /** Writes only the date, set order and exercise position of the set [id]; returns how many rows changed. */
    @Query("UPDATE workout_set SET date = :date, set_order = :order, exercise_position = :position WHERE id = :id")
    abstract suspend fun relocate(
        id: Long,
        date: LocalDate,
        order: Int,
        position: Int,
    ): Int

    @Upsert
    abstract suspend fun upsertComment(comment: WorkoutCommentEntity)

    @Query("DELETE FROM workout_comment WHERE date = :date")
    abstract suspend fun deleteComment(date: LocalDate): Int

    @Query("SELECT * FROM workout_time WHERE date = :date")
    abstract suspend fun getWorkoutTime(date: LocalDate): WorkoutTimeEntity?

    /** Gives the workout time of [from] the date [to], its start and end unchanged; returns how many rows changed. */
    @Query("UPDATE workout_time SET date = :to WHERE date = :from")
    abstract suspend fun moveWorkoutTime(
        from: LocalDate,
        to: LocalDate,
    ): Int

    @Query("DELETE FROM workout_time WHERE date = :date")
    abstract suspend fun deleteWorkoutTime(date: LocalDate): Int

    /** The storage code of the type of the exercise [id], or null if there is no such exercise. */
    @Query("SELECT type FROM exercise WHERE id = :id")
    abstract suspend fun getExerciseType(id: Long): String?

    @Query("SELECT * FROM workout_set WHERE exercise_id = :exerciseId ORDER BY date, set_order, id")
    abstract suspend fun getByExercise(exerciseId: Long): List<WorkoutSetEntity>

    /** Writes only the personal record column of the sets [ids]. */
    @Query("UPDATE workout_set SET is_personal_record = :marked WHERE id IN (:ids)")
    abstract suspend fun setMarked(
        ids: List<Long>,
        marked: Boolean,
    )

    // Supersets (LOG-11): read with their members in the day's order, written as rows; see `SupersetDao`.

    @Query("SELECT $SUPERSET_MEMBER_COLUMNS WHERE su.date = :date")
    abstract suspend fun getSupersetRowsOn(date: LocalDate): List<SupersetMemberRow>

    @Insert
    abstract suspend fun insertSuperset(superset: SupersetEntity): Long

    @Insert
    abstract suspend fun insertSupersetMembers(members: List<SupersetExerciseEntity>)

    /** Deletes the superset [id]; its member rows go with it through the foreign key. */
    @Query("DELETE FROM superset WHERE id = :id")
    abstract suspend fun deleteSuperset(id: Long): Int

    @Query("DELETE FROM superset_exercise WHERE superset_id = :supersetId AND exercise_id = :exerciseId")
    abstract suspend fun deleteSupersetMember(
        supersetId: Long,
        exerciseId: Long,
    ): Int

    /** Moves the superset [id] to [date]; its member rows follow through the foreign key (ON UPDATE CASCADE). */
    @Query("UPDATE superset SET date = :date WHERE id = :id")
    abstract suspend fun moveSuperset(
        id: Long,
        date: LocalDate,
    ): Int

    /** Writes only the exercise position of the sets of [exerciseId] on [date]. */
    @Query("UPDATE workout_set SET exercise_position = :position WHERE date = :date AND exercise_id = :exerciseId")
    abstract suspend fun setExercisePosition(
        date: LocalDate,
        exerciseId: Long,
        position: Int,
    )

    private suspend fun day(date: LocalDate): List<WorkoutSet> = getByDate(date).map { it.toDomain() }

    private suspend fun supersetsOn(date: LocalDate): List<Superset> = getSupersetRowsOn(date).toSupersets()

    /**
     * Adds copies of [picks] of the day [source] to [target] if the source day still holds [seen]
     * ([WorkoutTransfer.sourceIsUnchanged]) and [seenSupersets] ([SupersetTransfer.isUnchanged]); otherwise writes
     * nothing.
     */
    @Transaction
    open suspend fun copySets(
        source: LocalDate,
        target: LocalDate,
        seen: List<WorkoutSet>,
        seenSupersets: List<Superset>,
        picks: List<CopyPick>,
        rule: RecordRule,
    ): WorkoutCopyResult {
        val sourceDay = day(source)
        val sourceSupersets = supersetsOn(source)
        if (!WorkoutTransfer.sourceIsUnchanged(seen, sourceDay) ||
            !SupersetTransfer.isUnchanged(seenSupersets, sourceSupersets)
        ) {
            return WorkoutCopyResult.SourceChanged
        }
        return copyDay(source, sourceDay, picks, target, rule, sourceSupersets)
    }

    /** Copies the whole latest workout before [target] ([WorkoutTransfer.previousWorkoutDate]) to [target]. */
    @Transaction
    open suspend fun copyPreviousWorkout(
        target: LocalDate,
        rule: RecordRule,
    ): WorkoutCopyResult {
        val source =
            WorkoutTransfer.previousWorkoutDate(getDates(), target) ?: return WorkoutCopyResult.NothingToCopy
        val sourceDay = day(source)
        return copyDay(source, sourceDay, WorkoutTransfer.wholeDay(sourceDay), target, rule, supersetsOn(source))
    }

    /**
     * "Copy superset" (LOG-11): copies every set of the members of [seen] on its day to [target] and makes them a
     * superset there, if the superset is still [seen]; otherwise writes nothing.
     */
    @Transaction
    open suspend fun copySuperset(
        seen: Superset,
        target: LocalDate,
        rule: RecordRule,
    ): WorkoutCopyResult {
        val now = supersetsOn(seen.date).firstOrNull { it.id == seen.id }
        if (now == null || !SupersetTransfer.isUnchanged(listOf(seen), listOf(now))) {
            return WorkoutCopyResult.SourceChanged
        }
        val sourceDay = day(now.date)
        val picks = WorkoutTransfer.wholeDay(sourceDay.filter { it.exerciseId in now.exerciseIds })
        return copyDay(now.date, sourceDay, picks, target, rule, listOf(now))
    }

    /**
     * Stores the copies of [picks] on [target], recreates the [incoming] supersets there for the exercises that were
     * copied ([SupersetTransfer.carried]) and keeps every superset of [target] together, then rebuilds the marks.
     */
    private suspend fun copyDay(
        source: LocalDate,
        sourceDay: List<WorkoutSet>,
        picks: List<CopyPick>,
        target: LocalDate,
        rule: RecordRule,
        incoming: List<Superset>,
    ): WorkoutCopyResult {
        val copies =
            if (source ==
                target
            ) {
                emptyList()
            } else {
                WorkoutTransfer.copies(sourceDay, picks, day(target), target)
            }
        if (copies.isEmpty()) return WorkoutCopyResult.NothingToCopy
        return WorkoutCopyResult.Copied(source, store(copies, target, incoming, rule))
    }

    /**
     * "Log all" of a routine day (RTN-03): adds [RoutineLogRequest.sets] of exercises that still exist to the date
     * after its exercises ([WorkoutTransfer.logged]) and recreates [RoutineLogRequest.supersets] there like a copy;
     * nothing when no set is left.
     */
    @Transaction
    open suspend fun logRoutineDay(
        request: RoutineLogRequest,
        rule: RecordRule,
    ): RoutineLogResult {
        val known =
            request.sets
                .map { it.exerciseId }
                .distinct()
                .filter { getExerciseType(it) != null }
                .toSet()
        val added =
            WorkoutTransfer.logged(
                request.sets.filter { it.exerciseId in known },
                day(request.date),
                request.date,
            )
        if (added.isEmpty()) return RoutineLogResult.NothingToLog
        return RoutineLogResult.Logged(store(added, request.date, request.supersets, rule))
    }

    /**
     * Stores [added] (sets for [target], their order and position decided) and recreates the [incoming] supersets on
     * [target] for the exercises that got sets ([SupersetTransfer.carried]), keeps every superset of [target]
     * together, then rebuilds the marks. Returns the stored sets as they are afterwards, in the order of [added]. A
     * drop among [added] names its set by its place there ([DropChainWrites.batchRef]); it is inserted without a
     * parent and linked to its set's new id in this transaction ([DropChainWrites.batchLinks]).
     */
    private suspend fun store(
        added: List<WorkoutSet>,
        target: LocalDate,
        incoming: List<Superset>,
        rule: RecordRule,
    ): List<WorkoutSet> {
        val ids = insert(DropChainWrites.withoutBatchRefs(added).map { it.toEntity() })
        for ((id, parentId) in DropChainWrites.batchLinks(added, ids)) setParent(id, parentId)
        val targetSupersets = supersetsOn(target)
        createSupersets(
            SupersetTransfer.carried(incoming, added.map { it.exerciseId }.toSet(), targetSupersets),
            target,
        )
        keepSupersetsTogether(target)
        rebuildMarks(added.map { it.exerciseId }, rule)
        val stored = getByIds(ids).associateBy { it.id }
        return ids.map { stored.getValue(it).toDomain() }
    }

    /** Makes each of [carried] a new superset on [target] with its source's name, colour and options. */
    private suspend fun createSupersets(
        carried: List<CarriedSuperset>,
        target: LocalDate,
    ) {
        for (superset in carried) {
            val source = superset.source
            val id =
                insertSuperset(
                    SupersetEntity(
                        0,
                        target,
                        source.name,
                        source.color,
                        source.jumpBetweenExercises,
                        source.restAfterFullRound,
                    ),
                )
            insertSupersetMembers(superset.exerciseIds.map { SupersetExerciseEntity(id, target, it) })
        }
    }

    /** Puts every superset of [date] together where its first member is ([SupersetOrder.grouped]). */
    private suspend fun keepSupersetsTogether(date: LocalDate) {
        val sets = getByDate(date)
        val order = SupersetOrder.grouped(dayOrder(sets), supersetsOn(date).map { it.exerciseIds })
        storeDayOrder(sets, order) { exerciseId, position -> setExercisePosition(date, exerciseId, position) }
    }

    /**
     * Moves the workout of [WorkoutMovePlan.from] to [WorkoutMovePlan.to], except its sets [WorkoutMovePlan.kept]
     * (GAP-02), if both days still hold exactly [confirmed] and the move is allowed ([WorkoutMove.refusal]); otherwise
     * writes nothing. What is written is decided by [WorkoutMoveWrites] from the days as they are in this transaction.
     */
    @Transaction
    open suspend fun moveWorkout(
        confirmed: WorkoutMovePlan,
        rule: RecordRule,
    ): WorkoutMoveResult {
        val from = confirmed.from
        val to = confirmed.to
        val fromSets = day(from)
        val toSets = day(to)
        val fromSupersets = supersetsOn(from)
        val toSupersets = supersetsOn(to)
        val kept = confirmed.kept.toSet()
        val current =
            WorkoutMove.plan(
                from = from,
                to = to,
                fromSets = fromSets,
                fromComment = getComment(from),
                toSets = toSets,
                toComment = getComment(to),
                fromSupersets = fromSupersets,
                toSupersets = toSupersets,
                fromTime = getWorkoutTime(from)?.toDomain(),
                toTime = getWorkoutTime(to)?.toDomain(),
                kept = kept,
            )
        val notMoved =
            if (current != confirmed) {
                WorkoutMoveResult.Changed(current)
            } else {
                WorkoutMove.refusal(current)?.let(WorkoutMoveResult::Refused)
            }
        if (notMoved != null) return notMoved
        val writes = WorkoutMoveWrites.of(fromSets, kept, toSets, fromSupersets, toSupersets)
        // The supersets first: the triggers of schema 8 would dissolve a superset whose sets leave before it does.
        writeSupersetSteps(writes.supersets, to)
        for (move in writes.moves) {
            // Each statement must move exactly its row; anything else undoes the whole move.
            check(relocate(move.setId, to, move.order, move.exercisePosition) == 1) { "Set ${move.setId} not moved" }
        }
        for (move in writes.sourceOrder) {
            check(relocate(move.setId, from, move.order, move.exercisePosition) == 1) {
                "Set ${move.setId} not renumbered"
            }
        }
        createSupersets(writes.created, to)
        val joined = WorkoutMove.joinedComment(current)
        if (joined != null && joined != current.target.comment) upsertComment(WorkoutCommentEntity(to, joined))
        if (current.moved.comment != null) check(deleteComment(from) == 1) { "Comment of $from not moved" }
        moveWorkoutTime(current)
        keepSupersetsTogether(to)
        rebuildMarks(writes.recordExerciseIds, rule)
        return WorkoutMoveResult.Moved(current)
    }

    /**
     * Writes what becomes of each superset of the source day before its sets move ([SupersetMoveStep]): one that
     * goes along is moved to [to] without its members that leave it, one that stays loses the members without a set
     * left there, and one with fewer than two exercises on either day is deleted. Members are removed before the
     * superset moves, and a superset that moves or stays keeps at least two, so the trigger does not dissolve it
     * meanwhile.
     */
    private suspend fun writeSupersetSteps(
        steps: List<SupersetMoveStep>,
        to: LocalDate,
    ) {
        for (step in steps) {
            val id = step.supersetId
            when (step) {
                is SupersetMoveStep.Moved -> {
                    step.leaving.forEach { deleteSupersetMember(id, it) }
                    check(moveSuperset(id, to) == 1) { "Superset $id not moved" }
                }

                is SupersetMoveStep.Stays -> {
                    step.leaving.forEach { check(deleteSupersetMember(id, it) == 1) { "Member $it of $id left" } }
                }

                is SupersetMoveStep.Dissolved -> {
                    check(deleteSuperset(id) == 1) { "Superset $id not dissolved" }
                }
            }
        }
    }

    /**
     * The workout time (LOG-10) goes along with the workout unless the target day has one of its own: that one is
     * kept and the moved day's is deleted ([WorkoutMove.timeAfter]), which the user confirmed.
     */
    private suspend fun moveWorkoutTime(plan: WorkoutMovePlan) {
        if (plan.moved.time == null) return
        if (WorkoutMove.dropsMovedTime(plan)) {
            check(deleteWorkoutTime(plan.from) == 1) { "Workout time of ${plan.from} not dropped" }
        } else {
            check(moveWorkoutTime(plan.from, plan.to) == 1) { "Workout time of ${plan.from} not moved" }
        }
    }

    /** Makes the marks of every exercise of [exerciseIds] what [rule] says for its sets now. */
    private suspend fun rebuildMarks(
        exerciseIds: List<Long>,
        rule: RecordRule,
    ) {
        for (exerciseId in exerciseIds.distinct()) {
            val type = StorageCodes.exerciseType(getExerciseType(exerciseId) ?: continue)
            val sets = getByExercise(exerciseId)
            applyRecordMarks(sets, rule.recordIds(type, sets.map { it.toDomain() }), ::setMarked)
        }
    }
}
