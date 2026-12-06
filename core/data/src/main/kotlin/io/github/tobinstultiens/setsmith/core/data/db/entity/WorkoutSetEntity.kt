package io.github.tobinstultiens.setsmith.core.data.db.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import java.time.LocalDate

/**
 * One logged set, in canonical units: kilograms, metres and seconds.
 *
 * `set_type` and `parent_set_id` hold drop sets (EFF-01): a drop has set type `DROP` and names the set it follows.
 * Deleting a set deletes its drops in the same transaction (`WorkoutSetDao.deleteChain`); the foreign key's SET NULL
 * only keeps the table free of dangling references should a row ever be deleted another way.
 *
 * Added in version 16 (EFF-01), kept last where `ALTER TABLE ... ADD COLUMN` puts them: the set's [effort], what a
 * routine planned for it ([planRepsMin], [planRepsMax], [planEffort]), the percentage a drop was made with
 * ([dropPercent]) and whether the set is planned rather than done ([isPlanned]). Every set from before is done.
 */
@Entity(
    tableName = "workout_set",
    foreignKeys = [
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exercise_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = WorkoutSetEntity::class,
            parentColumns = ["id"],
            childColumns = ["parent_set_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("exercise_id", "date"),
        Index("date"),
        Index("parent_set_id"),
    ],
)
internal data class WorkoutSetEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "exercise_id")
    val exerciseId: Long,
    @ColumnInfo(name = "date")
    val date: LocalDate,
    /** Position among the sets of the same exercise on the same date, starting at 1. */
    @ColumnInfo(name = "set_order")
    val order: Int,
    @ColumnInfo(name = "weight_kg", defaultValue = "0")
    val weightKg: Double,
    @ColumnInfo(name = "reps", defaultValue = "0")
    val reps: Int,
    @ColumnInfo(name = "distance_m", defaultValue = "0")
    val distanceMetres: Double,
    @ColumnInfo(name = "duration_s", defaultValue = "0")
    val durationSeconds: Long,
    /** Storage code of the distance unit, see `StorageCodes`. */
    @ColumnInfo(name = "distance_unit", defaultValue = "m")
    val distanceUnit: String,
    @ColumnInfo(name = "comment", defaultValue = "")
    val comment: String,
    @ColumnInfo(name = "is_completed", defaultValue = "0")
    val isCompleted: Boolean,
    @ColumnInfo(name = "is_personal_record", defaultValue = "0")
    val isPersonalRecord: Boolean,
    /** Storage code of the set type, see `StorageCodes`. */
    @ColumnInfo(name = "set_type", defaultValue = "NORMAL")
    val setType: String,
    @ColumnInfo(name = "parent_set_id")
    val parentSetId: Long?,
    /**
     * Position of the set's exercise among the exercises of its date (added in version 6, LOG-07), the same for all
     * sets of one exercise on one date; see `WorkoutOrder`. Kept last, where `ALTER TABLE ... ADD COLUMN` puts it.
     */
    @ColumnInfo(name = "exercise_position", defaultValue = "0")
    val exercisePosition: Int = 0,
    /** Effort from 6 to 10, or null (EFF-01). A stored value outside that range reads as no effort. */
    @ColumnInfo(name = "effort")
    val effort: Int? = null,
    /** The planned rep range's fewest reps, copied from the routine (EFF-01); with [planRepsMax], or both null. */
    @ColumnInfo(name = "plan_reps_min")
    val planRepsMin: Int? = null,
    @ColumnInfo(name = "plan_reps_max")
    val planRepsMax: Int? = null,
    /** The routine's target effort, copied when the routine day was logged (EFF-01). */
    @ColumnInfo(name = "plan_effort")
    val planEffort: Int? = null,
    /** For a drop made with a percentage of its set's weight, that percentage (EFF-01). */
    @ColumnInfo(name = "drop_percent")
    val dropPercent: Int? = null,
    /** 1 for a planned set (written by a routine, not done yet), 0 for a done set (EFF-01). */
    @ColumnInfo(name = "is_planned", defaultValue = "0")
    val isPlanned: Boolean = false,
)
