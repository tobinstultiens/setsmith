package io.github.tobinstultiens.setsmith.core.data.db.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import java.time.LocalDate

/** The comment on one day's workout; the date is the key, so there is at most one per day. */
@Entity(tableName = "workout_comment")
internal data class WorkoutCommentEntity(
    @PrimaryKey
    @ColumnInfo(name = "date")
    val date: LocalDate,
    @ColumnInfo(name = "comment")
    val comment: String,
)
