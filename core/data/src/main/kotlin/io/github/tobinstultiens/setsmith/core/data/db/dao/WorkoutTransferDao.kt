package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import io.github.tobinstultiens.setsmith.core.data.db.StorageCodes
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutCommentEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutSetEntity
import io.github.tobinstultiens.setsmith.core.data.repository.toDomain
import io.github.tobinstultiens.setsmith.core.data.repository.toEntity
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutMove
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTransfer
import io.github.tobinstultiens.setsmith.core.domain.model.CopyPick
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMovePlan
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMoveResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Copying and moving a day's workout (LOG-08). Every write is one write transaction: it reads both days, checks them
 * against what the user saw, writes, and rebuilds the record marks of the exercises it added or moved sets of, so a
 * failure anywhere leaves every table as it was. Which rows change is decided by the domain ([WorkoutTransfer],
 * [WorkoutMove]); this class only reads and writes them.
 */
@Dao
internal abstract class WorkoutTransferDao {
    @Query("SELECT DISTINCT date FROM workout_set")
    abstract fun observeDates(): Flow<List<LocalDate>>

    @Query("SELECT DISTINCT date FROM workout_set")
    abstract suspend fun getDates(): List<LocalDate>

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

    private suspend fun day(date: LocalDate): List<WorkoutSet> = getByDate(date).map { it.toDomain() }

    /**
     * Adds copies of [picks] of the day [source] to [target] if the source day still holds [seen]
     * ([WorkoutTransfer.sourceIsUnchanged]); otherwise writes nothing.
     */
    @Transaction
    open suspend fun copySets(
        source: LocalDate,
        target: LocalDate,
        seen: List<WorkoutSet>,
        picks: List<CopyPick>,
        rule: RecordRule,
    ): WorkoutCopyResult {
        val sourceDay = day(source)
        if (!WorkoutTransfer.sourceIsUnchanged(seen, sourceDay)) return WorkoutCopyResult.SourceChanged
        return copyDay(source, sourceDay, picks, target, rule)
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
        return copyDay(source, sourceDay, WorkoutTransfer.wholeDay(sourceDay), target, rule)
    }

    private suspend fun copyDay(
        source: LocalDate,
        sourceDay: List<WorkoutSet>,
        picks: List<CopyPick>,
        target: LocalDate,
        rule: RecordRule,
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
        val ids = insert(copies.map { it.toEntity() })
        rebuildMarks(copies.map { it.exerciseId }, rule)
        val stored = getByIds(ids).associateBy { it.id }
        return WorkoutCopyResult.Copied(source, ids.map { stored.getValue(it).toDomain() })
    }

    /**
     * Moves the workout of [WorkoutMovePlan.from] to [WorkoutMovePlan.to] if both days still hold exactly [confirmed]
     * and the move is allowed ([WorkoutMove.refusal]); otherwise writes nothing.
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
        val current = WorkoutMove.plan(from, to, fromSets, getComment(from), toSets, getComment(to))
        val notMoved =
            if (current != confirmed) {
                WorkoutMoveResult.Changed(current)
            } else {
                WorkoutMove.refusal(current)?.let(WorkoutMoveResult::Refused)
            }
        if (notMoved != null) return notMoved
        for (move in WorkoutMove.moves(fromSets, toSets)) {
            // Each statement must move exactly its row; anything else undoes the whole move.
            check(relocate(move.setId, to, move.order, move.exercisePosition) == 1) { "Set ${move.setId} not moved" }
        }
        val joined = WorkoutMove.joinedComment(current)
        if (joined != null && joined != current.target.comment) upsertComment(WorkoutCommentEntity(to, joined))
        if (current.moved.comment != null) check(deleteComment(from) == 1) { "Comment of $from not moved" }
        rebuildMarks(fromSets.map { it.exerciseId }, rule)
        return WorkoutMoveResult.Moved(current)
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
