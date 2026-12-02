package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Dao
import androidx.room3.Embedded
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import io.github.tobinstultiens.setsmith.core.data.db.entity.MeasurementEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.MeasurementEntryEntity
import kotlinx.coroutines.flow.Flow

/** A measurement row with its latest entry, or null when it has no entries. */
internal data class MeasurementWithLatestEntry(
    @Embedded
    val measurement: MeasurementEntity,
    @Embedded(prefix = "latest_")
    val latest: MeasurementEntryEntity?,
)

@Dao
internal abstract class MeasurementDao {
    @Query("SELECT * FROM measurement ORDER BY position, id")
    abstract fun observeAll(): Flow<List<MeasurementEntity>>

    /**
     * The enabled measurements in order, each joined with its latest entry: the one with the
     * latest date and time, and of two at the same time the one added last.
     */
    @Query(
        """
        SELECT measurement.*,
            latest.id AS latest_id,
            latest.measurement_id AS latest_measurement_id,
            latest.date_time AS latest_date_time,
            latest.value AS latest_value,
            latest.comment AS latest_comment
        FROM measurement
        LEFT JOIN measurement_entry AS latest ON latest.id = (
            SELECT newest.id FROM measurement_entry AS newest
            WHERE newest.measurement_id = measurement.id
            ORDER BY newest.date_time DESC, newest.id DESC
            LIMIT 1
        )
        WHERE measurement.is_enabled = 1
        ORDER BY measurement.position, measurement.id
        """,
    )
    abstract fun observeEnabledWithLatest(): Flow<List<MeasurementWithLatestEntry>>

    @Query("SELECT * FROM measurement WHERE id = :id")
    abstract suspend fun getById(id: Long): MeasurementEntity?

    @Query("SELECT MAX(position) FROM measurement")
    abstract suspend fun lastPosition(): Int?

    @Insert
    abstract suspend fun insert(measurement: MeasurementEntity): Long

    /**
     * Stores [measurement] after all existing measurements and returns it as stored. Reading the
     * last position and inserting happen in one write transaction, so two measurements added at
     * the same time never get the same position.
     */
    @Transaction
    open suspend fun insertAtEnd(measurement: MeasurementEntity): MeasurementEntity {
        val positioned = measurement.copy(id = 0, position = (lastPosition() ?: -1) + 1)
        return positioned.copy(id = insert(positioned))
    }

    @Query("UPDATE measurement SET is_enabled = :enabled WHERE id = :id")
    abstract suspend fun setEnabled(
        id: Long,
        enabled: Boolean,
    )

    @Query("UPDATE measurement SET position = :position WHERE id = :id")
    abstract suspend fun setPosition(
        id: Long,
        position: Int,
    )

    /** Gives the measurements in [ids] the positions 0, 1, 2, ... in one transaction. */
    @Transaction
    open suspend fun reorder(ids: List<Long>) {
        ids.forEachIndexed { index, id -> setPosition(id, index) }
    }
}
