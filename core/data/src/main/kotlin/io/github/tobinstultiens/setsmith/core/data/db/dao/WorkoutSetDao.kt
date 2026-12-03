package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import io.github.tobinstultiens.setsmith.core.data.db.StorageCodes
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutSetEntity
import io.github.tobinstultiens.setsmith.core.data.repository.toDomain
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
internal abstract class WorkoutSetDao {
    /**
     * The sets of [date] in workout order: exercises in the order they were first logged that day
     * (lowest set id), then each exercise's sets by their order.
     */
    @Query(
        """
        SELECT * FROM workout_set
        WHERE date = :date
        ORDER BY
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

    /** The sets from [from] to [to], both included. Dates are stored as ISO text, which sorts by date. */
    @Query("SELECT * FROM workout_set WHERE date BETWEEN :from AND :to ORDER BY date, id")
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

    @Insert
    abstract suspend fun insert(set: WorkoutSetEntity): Long

    /**
     * Stores [set] after the existing sets of its exercise on its date and returns it as stored.
     * Reading the last position and inserting happen in one write transaction, so two sets added
     * at the same time never get the same position.
     */
    @Transaction
    open suspend fun insertAtEnd(set: WorkoutSetEntity): WorkoutSetEntity {
        val positioned = set.copy(id = 0, order = (lastOrder(set.exerciseId, set.date) ?: 0) + 1)
        return positioned.copy(id = insert(positioned))
    }

    @Update
    abstract suspend fun update(set: WorkoutSetEntity)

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
}
