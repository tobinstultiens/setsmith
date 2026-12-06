package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import io.github.tobinstultiens.setsmith.core.data.db.GoalTypeCodes
import io.github.tobinstultiens.setsmith.core.data.db.StorageCodes
import io.github.tobinstultiens.setsmith.core.data.db.entity.ExerciseEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.GoalEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.PredefinedSetEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutSetEntity
import io.github.tobinstultiens.setsmith.core.data.repository.toDomain
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseRules
import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedPlanRules
import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedSetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeImpact
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseNameTakenException
import io.github.tobinstultiens.setsmith.core.domain.repository.WeightRewrite
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** How an [ExerciseDao.updateWithHistory] ended. */
internal enum class ExerciseWrite {
    UPDATED,

    /** Nothing written: the exercise's type, unit or history is not what the update was planned from. */
    CHANGED,

    /** Nothing written: there is no such exercise. */
    NOT_FOUND,
}

/**
 * What deleting an exercise removes with it: its logged sets, its places in the days of that many routines and its
 * goals.
 */
internal data class ExerciseContentsRow(
    val setCount: Int,
    val routineCount: Int,
    val goalCount: Int = 0,
)

/** How much one exercise was used: the days with a set of it and the latest of them (EXR-03). */
internal data class ExerciseUsageRow(
    val exerciseId: Long,
    val workoutCount: Int,
    val lastDate: LocalDate,
)

/**
 * Exercises, and the writes that change an exercise together with its logged sets. The writes the app makes
 * ([insertIfNameFree], [updateWithHistory], [deleteIfContentsAre], [setFavourite], [updateNotes], [setBarWeight])
 * each run in one write transaction; Room runs write transactions one at a time, so what such a method reads cannot
 * change before it writes.
 */
@Dao
internal interface ExerciseDao {
    @Query("SELECT * FROM exercise ORDER BY name COLLATE NOCASE, id")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercise WHERE category_id = :categoryId ORDER BY name COLLATE NOCASE, id")
    fun observeByCategory(categoryId: Long): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercise WHERE id = :id")
    suspend fun getById(id: Long): ExerciseEntity?

    @Query("SELECT name FROM exercise WHERE id != :id")
    suspend fun namesExcept(id: Long): List<String>

    /** Stores [exercise] as it is. The app uses [insertIfNameFree]. */
    @Insert
    suspend fun insert(exercise: ExerciseEntity): Long

    /** Replaces the whole row. The app uses [updateWithHistory]. */
    @Update
    suspend fun update(exercise: ExerciseEntity)

    /** Every set logged for the exercise [exerciseId], done or planned, by date, position and id. */
    @Query("SELECT * FROM workout_set WHERE exercise_id = :exerciseId ORDER BY date, set_order, id")
    suspend fun setsOf(exerciseId: Long): List<WorkoutSetEntity>

    /** The done sets of the exercise [exerciseId] (its history; planned sets count nowhere, EFF-01), as [setsOf]. */
    @Query("SELECT * FROM workout_set WHERE exercise_id = :exerciseId AND is_planned = 0 ORDER BY date, set_order, id")
    suspend fun doneSetsOf(exerciseId: Long): List<WorkoutSetEntity>

    /**
     * The number of sets logged for the exercise [id], of the routines it is in (in any of their days) and of its
     * goals, or null if there is no such exercise. Sets are counted as everywhere (EFF-01, `SetCounting.count`): done
     * sets, a set with its drops once.
     */
    @Query(
        """
        SELECT (SELECT COUNT(*) FROM workout_set WHERE exercise_id = :id AND $COUNTED_SET) AS setCount,
            (SELECT COUNT(DISTINCT routine_day.routine_id) FROM routine_exercise
                JOIN routine_day ON routine_day.id = routine_exercise.routine_day_id
                WHERE routine_exercise.exercise_id = :id) AS routineCount,
            (SELECT COUNT(*) FROM goal WHERE exercise_id = :id) AS goalCount
        FROM exercise WHERE id = :id
        """,
    )
    suspend fun contentsOf(id: Long): ExerciseContentsRow?

    /** Stars or unstars the exercise [id]; nothing else of it changes. */
    @Query("UPDATE exercise SET is_favourite = :isFavourite WHERE id = :id")
    suspend fun setFavourite(
        id: Long,
        isFavourite: Boolean,
    )

    /**
     * Writes only the bar weight of the exercise [id] (TLS-03), null for the default bar; the number of rows written
     * (0 if it is gone).
     */
    @Query("UPDATE exercise SET bar_weight_kg = :barWeightKg WHERE id = :id")
    suspend fun setBarWeight(
        id: Long,
        barWeightKg: Double?,
    ): Int

    /** Writes only the notes and the link of the exercise [id]; the number of rows written (0 if it is gone). */
    @Query("UPDATE exercise SET notes = :notes, link = :link WHERE id = :id")
    suspend fun updateNotes(
        id: Long,
        notes: String,
        link: String,
    ): Int

    /**
     * Per exercise with at least one done set: the number of distinct dates with a done set of it and the latest
     * date, for every exercise in one query. Emits again whenever sets change. Planned sets (EFF-01) are not used.
     */
    @Query(
        """
        SELECT exercise_id AS exerciseId, COUNT(DISTINCT date) AS workoutCount, MAX(date) AS lastDate
        FROM workout_set WHERE is_planned = 0 GROUP BY exercise_id
        """,
    )
    fun observeUsage(): Flow<List<ExerciseUsageRow>>

    @Query(
        """
        UPDATE workout_set
        SET weight_kg = :weightKg, reps = :reps, distance_m = :distanceMetres, distance_unit = :distanceUnit,
            duration_s = :durationSeconds
        WHERE id = :id
        """,
    )
    suspend fun setValues(
        id: Long,
        weightKg: Double,
        reps: Int,
        distanceMetres: Double,
        distanceUnit: String,
        durationSeconds: Long,
    )

    /** The predefined sets (RTN-02) of every routine exercise of the exercise [exerciseId]. */
    @Query(
        """
        SELECT predefined_set.* FROM predefined_set
        JOIN routine_exercise ON routine_exercise.id = predefined_set.routine_exercise_id
        WHERE routine_exercise.exercise_id = :exerciseId ORDER BY predefined_set.id
        """,
    )
    suspend fun predefinedSetsOf(exerciseId: Long): List<PredefinedSetEntity>

    /** Writes only the plan columns of the predefined set [id] (EFF-01). */
    @Query("UPDATE predefined_set SET reps_max = :repsMax, effort = :effort, drops = :drops WHERE id = :id")
    suspend fun setPredefinedPlan(
        id: Long,
        repsMax: Int?,
        effort: Int?,
        drops: String?,
    )

    @Query(
        """
        UPDATE predefined_set SET weight_kg = :weightKg, reps = :reps, distance_m = :distanceMetres,
            distance_unit = :distanceUnit, duration_s = :durationSeconds
        WHERE id = :id
        """,
    )
    suspend fun setPredefinedValues(
        id: Long,
        weightKg: Double?,
        reps: Int?,
        distanceMetres: Double?,
        distanceUnit: String?,
        durationSeconds: Long?,
    )

    @Query("UPDATE workout_set SET weight_kg = :weightKg WHERE id = :id")
    suspend fun setWeight(
        id: Long,
        weightKg: Double,
    )

    @Query("DELETE FROM workout_set WHERE id = :id")
    suspend fun deleteSet(id: Long)

    /** Writes only the personal record column of the sets [ids]. */
    @Query("UPDATE workout_set SET is_personal_record = :marked WHERE id IN (:ids)")
    suspend fun setMarked(
        ids: List<Long>,
        marked: Boolean,
    )

    /** The goals of the exercise [exerciseId] (PRG-07). */
    @Query("SELECT * FROM goal WHERE exercise_id = :exerciseId ORDER BY position, id")
    suspend fun goalsOf(exerciseId: Long): List<GoalEntity>

    @Query("DELETE FROM goal WHERE id IN (:ids)")
    suspend fun deleteGoals(ids: List<Long>)

    /** Also deletes the exercise's sets, with their comments, and its goals through the foreign keys. */
    @Query("DELETE FROM exercise WHERE id = :id")
    suspend fun deleteById(id: Long)

    /**
     * Stores [exercise] and returns its id, unless another exercise has the same name ignoring case. Ids start
     * at 1, so `namesExcept(0)` is every name.
     *
     * @throws ExerciseNameTakenException if the name is taken; nothing is stored.
     */
    @Transaction
    suspend fun insertIfNameFree(exercise: ExerciseEntity): Long {
        if (ExerciseRules.isNameTaken(exercise.name, namesExcept(id = 0))) {
            throw ExerciseNameTakenException(exercise.name)
        }
        return insert(exercise.copy(id = 0))
    }

    /**
     * Stores [exercise] over the row with its id and applies the type and unit change to its sets, if the stored
     * row still has the type and weight unit of [basedOn] and the type change does exactly [typeChange] to the
     * sets logged now (see `ExerciseUpdate`). Sets that are kept keep everything but the removed values (and
     * with [keepNumbers] their kilograms): date, position, comment, flags. The predefined sets of the exercise in
     * routines (RTN-02) change in the same transaction: a type change clears their removed fields and
     * [keepNumbers] rewrites their fixed weights ([rewritePredefinedSets]). So do its goals (PRG-07): a type change
     * deletes those whose type does not apply to the new type ([TypeChangeRules.isGoalDeleted]), which [typeChange]
     * counts. A goal with a type code this version does not know is neither counted nor deleted.
     *
     * @throws ExerciseNameTakenException if another exercise has the name; nothing is changed.
     */
    @Transaction
    suspend fun updateWithHistory(
        exercise: ExerciseEntity,
        basedOn: ExerciseEntity,
        typeChange: TypeChangeImpact?,
        keepNumbers: WeightRewrite?,
    ): ExerciseWrite {
        val current = getById(exercise.id) ?: return ExerciseWrite.NOT_FOUND
        if (ExerciseRules.isNameTaken(exercise.name, namesExcept(exercise.id))) {
            throw ExerciseNameTakenException(exercise.name)
        }
        val from = StorageCodes.exerciseType(current.type)
        val to = StorageCodes.exerciseType(exercise.type)
        val sets = setsOf(exercise.id).map { it.toDomain() }
        val goals =
            goalsOf(exercise.id).mapNotNull { row ->
                GoalTypeCodes.typeOrNull(row.goalType)?.let { type -> row.id to type }
            }
        val impact = if (from == to) null else TypeChangeRules.impact(from, to, sets, goals.map { it.second })
        val sameBasis = current.type == basedOn.type && current.weightUnit == basedOn.weightUnit
        // Written only if the user confirmed what this would do to the sets logged now.
        val confirmed = sameBasis && impact == typeChange
        if (confirmed) {
            rewriteSets(sets, from, to.takeIf { impact != null }, keepNumbers)
            rewritePredefinedSets(exercise.id, from, to.takeIf { it != from }, keepNumbers)
            if (impact != null) {
                val lost = goals.filter { (_, type) -> TypeChangeRules.isGoalDeleted(type, to) }.map { it.first }
                if (lost.isNotEmpty()) deleteGoals(lost)
            }
            // The bar weight (TLS-03) is not the editor's: it stays as stored, whatever the update holds.
            update(exercise.copy(barWeightKg = current.barWeightKg))
            if (impact != null || keepNumbers != null) {
                // The sets changed, so the marks are rebuilt under the type the exercise has now. An update that
                // only renames or moves the exercise touches no set.
                val after = setsOf(exercise.id)
                val wanted = PersonalRecords.recordSetIds(to, after.map { it.toDomain() })
                applyRecordMarks(after, wanted, ::setMarked)
            }
        }
        return if (confirmed) ExerciseWrite.UPDATED else ExerciseWrite.CHANGED
    }

    /**
     * Deletes the exercise [id], and through the foreign keys its sets, routine day entries and goals, if it holds
     * exactly [confirmed]. Counting and deleting are one transaction, so the rows removed are the rows counted.
     *
     * @return what the exercise held when this ran: equal to [confirmed] if it was deleted, different if it was kept
     * because it changed; null if there is no such exercise.
     */
    @Transaction
    suspend fun deleteIfContentsAre(
        id: Long,
        confirmed: ExerciseContentsRow,
    ): ExerciseContentsRow? {
        val current = contentsOf(id)
        if (current == confirmed) deleteById(id)
        return current
    }
}

/**
 * Applies a confirmed change to the logged [sets] of an exercise ([rewrite]); with a type change to [to], a deleted
 * set takes its drops with it (EFF-01, [TypeChangeRules.deletedIds]).
 */
private suspend fun ExerciseDao.rewriteSets(
    sets: List<WorkoutSet>,
    from: ExerciseType,
    to: ExerciseType?,
    keepNumbers: WeightRewrite?,
) {
    val deleted = if (to != null) TypeChangeRules.deletedIds(sets, from, to) else emptySet()
    for (set in sets) rewrite(set, from, to, keepNumbers, set.id in deleted)
}

/**
 * Applies a confirmed change to one logged [set]: with a type change to [to], deletes the set if it is left with
 * no value, or else stores it as a set of [to]; with [keepNumbers], rewrites its kilograms. Only what changes is
 * written; a set that only gets new kilograms has nothing else written.
 */
private suspend fun ExerciseDao.rewrite(
    set: WorkoutSet,
    from: ExerciseType,
    to: ExerciseType?,
    keepNumbers: WeightRewrite?,
    isDeleted: Boolean,
) {
    val values = SetValues.of(set)
    val kept = if (to == null) values else values.forType(to)
    val after =
        kept.copy(
            weightKg =
                keepNumbers?.let { WeightUnitRules.keptNumberKilograms(kept.weightKg, it.from, it.to) }
                    ?: kept.weightKg,
        )
    when {
        isDeleted -> {
            deleteSet(set.id)
        }

        after == values -> {
            // Nothing of this set changes: nothing is written.
        }

        after.copy(weightKg = values.weightKg) == values -> {
            setWeight(set.id, after.weightKg)
        }

        else -> {
            setValues(
                id = set.id,
                weightKg = after.weightKg,
                reps = after.reps,
                distanceMetres = after.distanceMetres,
                distanceUnit = StorageCodes.of(after.distanceUnit),
                durationSeconds = after.durationSeconds,
            )
        }
    }
}

/**
 * Applies a confirmed change to the predefined sets of the exercise [exerciseId] in every routine: with a type change
 * to [to], the fields it removes are cleared ([PredefinedSetRules.afterTypeChange]; a set is never deleted, an
 * all-blank set is allowed); with [keepNumbers], fixed weights keep their number ([PredefinedSetRules.withKeptNumbers]).
 * Only sets that change are written.
 */
private suspend fun ExerciseDao.rewritePredefinedSets(
    exerciseId: Long,
    from: ExerciseType,
    to: ExerciseType?,
    keepNumbers: WeightRewrite?,
) {
    if (to == null && keepNumbers == null) return
    for (row in predefinedSetsOf(exerciseId)) {
        val before = row.values()
        val typed = if (to == null) before else PredefinedSetRules.afterTypeChange(before, from, to)
        val after = keepNumbers?.let { PredefinedSetRules.withKeptNumbers(typed, it.from, it.to) } ?: typed
        val planBefore = row.plan()
        val planAfter = if (to == null) planBefore else PredefinedPlanRules.afterTypeChange(planBefore, from, to)
        if (planAfter != planBefore) {
            setPredefinedPlan(row.id, planAfter.repsMax, planAfter.effort?.value, planAfter.drops.code)
        }
        if (after != before) {
            setPredefinedValues(
                id = row.id,
                weightKg = after.weightKg,
                reps = after.reps,
                distanceMetres = after.distanceMetres,
                distanceUnit = after.distanceUnit?.let(StorageCodes::of),
                durationSeconds = after.durationSeconds,
            )
        }
    }
}
