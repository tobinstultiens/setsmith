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
 * `set_type` and `parent_set_id` are reserved for set types and drop sets (EXT-01, EXT-02).
 * Deleting a parent set clears `parent_set_id` on its children (SET NULL) so the table never
 * holds a dangling reference; what the app does with the children is for EXT-02 to decide
 * before it deletes.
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
)
