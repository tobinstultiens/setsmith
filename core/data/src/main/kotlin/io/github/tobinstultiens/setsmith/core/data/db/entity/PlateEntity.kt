package io.github.tobinstultiens.setsmith.core.data.db.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * A weight plate of the plate calculator (TLS-03, schema version 14). [weight] is in the plate's own [unit] (a code of
 * `PlateUnitCodes`: `kg` or `lb`), not in kilograms: 45 lb is stored as 45, so the calculator's sums stay exact.
 * Plates belong to no exercise; deleting exercises or workout history leaves them alone.
 */
@Entity(tableName = "plate")
internal data class PlateEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "weight")
    val weight: Double,
    @ColumnInfo(name = "unit")
    val unit: String,
    /** ARGB colour, one of the palette. */
    @ColumnInfo(name = "color")
    val color: Int,
    /** How many plates of this weight the user owns. */
    @ColumnInfo(name = "quantity")
    val quantity: Int,
    @ColumnInfo(name = "is_enabled")
    val isEnabled: Boolean,
    /** Place in the list of its unit; kept heaviest first by every write. */
    @ColumnInfo(name = "position")
    val position: Int,
    /** One of the default plates: never deleted, only switched off or restored. */
    @ColumnInfo(name = "is_default")
    val isDefault: Boolean,
)
