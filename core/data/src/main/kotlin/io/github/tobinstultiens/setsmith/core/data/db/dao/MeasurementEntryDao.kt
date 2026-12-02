package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import io.github.tobinstultiens.setsmith.core.data.db.entity.MeasurementEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
internal interface MeasurementEntryDao {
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
