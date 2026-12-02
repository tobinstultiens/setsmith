package io.github.tobinstultiens.setsmith.core.data.db.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "category")
internal data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    /** ARGB colour, `0xAARRGGBB`. */
    @ColumnInfo(name = "color")
    val color: Int,
    /**
     * Place in the manual order, from 0 (added in version 3). The default only exists because SQLite needs one
     * to add a NOT NULL column; every insert sets the position.
     */
    @ColumnInfo(name = "position", defaultValue = "0")
    val position: Int = 0,
)
