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
)
