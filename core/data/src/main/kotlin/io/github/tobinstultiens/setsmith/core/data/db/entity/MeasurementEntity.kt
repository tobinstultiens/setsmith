package io.github.tobinstultiens.setsmith.core.data.db.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import io.github.tobinstultiens.setsmith.core.data.db.MeasurementStorageCodes

/**
 * A body tracker measurement (since schema version 2), with its goal (since schema version 15, BDY-02).
 *
 * `built_in` is unique, so each built-in measurement exists at most once; measurements the user
 * adds have no code there (SQLite allows any number of NULLs in a unique index).
 */
@Entity(
    tableName = "measurement",
    indices = [Index(value = ["built_in"], unique = true)],
)
internal data class MeasurementEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    /** Storage code of the unit, see `StorageCodes`. */
    @ColumnInfo(name = "unit")
    val unit: String,
    @ColumnInfo(name = "custom_unit", defaultValue = "")
    val customUnit: String,
    /** Storage code of the built-in measurement, see `StorageCodes`; null for one the user added. */
    @ColumnInfo(name = "built_in")
    val builtIn: String?,
    @ColumnInfo(name = "is_enabled", defaultValue = "1")
    val isEnabled: Boolean,
    @ColumnInfo(name = "position")
    val position: Int,
    /** Storage code of the goal's kind, see `MeasurementStorageCodes`; `none` for no goal. */
    @ColumnInfo(name = "goal_kind", defaultValue = "'none'")
    val goalKind: String = MeasurementStorageCodes.NO_GOAL,
    /** The value of a specific-value goal in the stored unit, like an entry's value; NULL for every other kind. */
    @ColumnInfo(name = "goal_value")
    val goalValue: Double? = null,
    /**
     * Where the user stood when a specific-value goal was saved: the latest entry's value then (stored unit), NULL
     * when there was no entry or for every other kind.
     */
    @ColumnInfo(name = "goal_start")
    val goalStart: Double? = null,
)
