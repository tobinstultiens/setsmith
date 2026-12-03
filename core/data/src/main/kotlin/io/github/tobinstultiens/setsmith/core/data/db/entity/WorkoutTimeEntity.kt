package io.github.tobinstultiens.setsmith.core.data.db.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import java.time.LocalDate

/**
 * The time of one day's workout (LOG-10, schema version 9); the date is the key, so a day has at most one. A running
 * timer has a start and no end. Each moment is stored as UTC epoch milliseconds (what durations are taken from)
 * with the UTC offset in seconds the device had then (what shows the wall-clock time the user saw). The end's two
 * columns are both null or both set.
 */
@Entity(tableName = "workout_time")
internal data class WorkoutTimeEntity(
    @PrimaryKey
    @ColumnInfo(name = "date")
    val date: LocalDate,
    @ColumnInfo(name = "start_utc_ms")
    val startUtcMillis: Long,
    @ColumnInfo(name = "start_offset_s")
    val startOffsetSeconds: Int,
    @ColumnInfo(name = "end_utc_ms")
    val endUtcMillis: Long? = null,
    @ColumnInfo(name = "end_offset_s")
    val endOffsetSeconds: Int? = null,
)
