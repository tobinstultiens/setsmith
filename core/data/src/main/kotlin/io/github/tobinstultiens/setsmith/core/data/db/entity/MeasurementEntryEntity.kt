package io.github.tobinstultiens.setsmith.core.data.db.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import java.time.LocalDateTime

/**
 * One value of a measurement (since schema version 2), in the stored unit: kilograms for weights,
 * centimetres for lengths, as entered otherwise. Deleting a measurement deletes its entries.
 */
@Entity(
    tableName = "measurement_entry",
    foreignKeys = [
        ForeignKey(
            entity = MeasurementEntity::class,
            parentColumns = ["id"],
            childColumns = ["measurement_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("measurement_id", "date_time")],
)
internal data class MeasurementEntryEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "measurement_id")
    val measurementId: Long,
    @ColumnInfo(name = "date_time")
    val dateTime: LocalDateTime,
    @ColumnInfo(name = "value")
    val value: Double,
    @ColumnInfo(name = "comment", defaultValue = "")
    val comment: String,
)
