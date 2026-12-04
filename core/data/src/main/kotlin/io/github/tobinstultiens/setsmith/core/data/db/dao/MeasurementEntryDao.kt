package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Embedded
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import io.github.tobinstultiens.setsmith.core.data.db.entity.MeasurementEntryEntity
import kotlinx.coroutines.flow.Flow

/** An entry of the combined history with the value of the entry before it (null for the first). */
internal data class HistoryEntryRow(
    @Embedded
    val entry: MeasurementEntryEntity,
    @ColumnInfo(name = "previous_value")
    val previousValue: Double?,
)

@Dao
internal interface MeasurementEntryDao {
    /**
     * The entries of all measurements for the combined history, newest date first; within a date in the measurements'
     * order, within one measurement newest first. [measurementId] and the date-time bounds [from] (inclusive) and
     * [until] (exclusive), as fixed-width text like the column, each narrow the result when not null. Each row carries
     * the value of the entry before it in the same measurement (earlier date and time, or the same and added first):
     * a correlated lookup on the (measurement_id, date_time) index, so nothing is joined in memory. At most [limit] rows.
     */
    @Query(
        """
        SELECT e.*, (
            SELECT p.value FROM measurement_entry AS p
            WHERE p.measurement_id = e.measurement_id
              AND (p.date_time < e.date_time OR (p.date_time = e.date_time AND p.id < e.id))
            ORDER BY p.date_time DESC, p.id DESC
            LIMIT 1
        ) AS previous_value
        FROM measurement_entry AS e
        JOIN measurement AS m ON m.id = e.measurement_id
        WHERE (:measurementId IS NULL OR e.measurement_id = :measurementId)
          AND (:from IS NULL OR e.date_time >= :from)
          AND (:until IS NULL OR e.date_time < :until)
        ORDER BY substr(e.date_time, 1, 10) DESC, m.position, m.id, e.date_time DESC, e.id DESC
        LIMIT :limit
        """,
    )
    fun observeHistory(
        measurementId: Long?,
        from: String?,
        until: String?,
        limit: Int,
    ): Flow<List<HistoryEntryRow>>

    @Query("SELECT DISTINCT measurement_id FROM measurement_entry")
    fun observeMeasurementIdsWithEntries(): Flow<List<Long>>

    /** The entries of one measurement, newest first; of two at the same time the one added last first. */
    @Query("SELECT * FROM measurement_entry WHERE measurement_id = :measurementId ORDER BY date_time DESC, id DESC")
    fun observeByMeasurement(measurementId: Long): Flow<List<MeasurementEntryEntity>>

    @Query("SELECT * FROM measurement_entry WHERE id = :id")
    suspend fun getById(id: Long): MeasurementEntryEntity?

    @Insert
    suspend fun insert(entry: MeasurementEntryEntity): Long

    @Update
    suspend fun update(entry: MeasurementEntryEntity)

    @Query("DELETE FROM measurement_entry WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** Deletes every entry of one measurement in a single statement. */
    @Query("DELETE FROM measurement_entry WHERE measurement_id = :measurementId")
    suspend fun deleteAllOf(measurementId: Long)
}
