package io.github.tobinstultiens.setsmith.core.data.db.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

@Entity(
    tableName = "exercise",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("category_id")],
)
internal data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "category_id")
    val categoryId: Long,
    /** Storage code of the exercise type, see `StorageCodes`. */
    @ColumnInfo(name = "type")
    val type: String,
    /** Free text; empty when the exercise has none (added in version 4). */
    @ColumnInfo(name = "notes", defaultValue = "")
    val notes: String = "",
    /**
     * Storage code of the unit its weights are shown in, see `StorageCodes` (added in version 4). Existing
     * exercises and the starter exercises follow the app's unit system.
     */
    @ColumnInfo(name = "weight_unit", defaultValue = "app")
    val weightUnit: String = "app",
    /** A web address, trimmed as typed; empty when the exercise has none (added in version 7). */
    @ColumnInfo(name = "link", defaultValue = "")
    val link: String = "",
    /** The exercise's own weight increment in kilograms; null means the app's (added in version 7). */
    @ColumnInfo(name = "weight_increment_kg")
    val weightIncrementKg: Double? = null,
    /** The default rest time in whole seconds; null means the app's default (added in version 7). */
    @ColumnInfo(name = "rest_seconds")
    val restSeconds: Long? = null,
    /** Stored code of the default graph (`GraphMetric.code`); null when none (added in version 7). */
    @ColumnInfo(name = "default_graph")
    val defaultGraph: String? = null,
    /** Starred in the picker (added in version 7). */
    @ColumnInfo(name = "is_favourite", defaultValue = "0")
    val isFavourite: Boolean = false,
    /**
     * The exercise's own bar weight for the plate calculator in kilograms; null means the default bar of its unit
     * (added in version 14). Written only by `ExerciseDao.setBarWeight`.
     */
    @ColumnInfo(name = "bar_weight_kg")
    val barWeightKg: Double? = null,
    /**
     * The equipment it can be done with (EQP-01, added in version 18): the codes of the set in a fixed order, see
     * `EquipmentCodes`; empty for none ("Other").
     */
    @ColumnInfo(name = "equipment", defaultValue = "")
    val equipment: String = "",
)
