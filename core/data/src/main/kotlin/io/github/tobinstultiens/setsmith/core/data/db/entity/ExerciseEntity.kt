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
)
