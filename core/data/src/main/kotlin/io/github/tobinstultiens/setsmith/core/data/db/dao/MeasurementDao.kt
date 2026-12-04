package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Dao
import androidx.room3.Embedded
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import io.github.tobinstultiens.setsmith.core.data.db.entity.MeasurementEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.MeasurementEntryEntity
import kotlinx.coroutines.flow.Flow

/**
 * A measurement row with its latest entry, or null when it has no entries; and for its goal (BDY-02) the entry before
 * the latest (null with fewer than two) and the first entry.
 */
internal data class MeasurementWithLatestEntry(
    @Embedded
    val measurement: MeasurementEntity,
    @Embedded(prefix = "latest_")
    val latest: MeasurementEntryEntity?,
    @Embedded(prefix = "previous_")
    val previous: MeasurementEntryEntity? = null,
    @Embedded(prefix = "earliest_")
    val first: MeasurementEntryEntity? = null,
)

@Dao
internal abstract class MeasurementDao {
    @Query("SELECT * FROM measurement ORDER BY position, id")
    abstract fun observeAll(): Flow<List<MeasurementEntity>>

    /**
     * The enabled measurements in order, each joined with its latest entry: the one with the
     * latest date and time, and of two at the same time the one added last; with the entry just
     * before that one in the same order, and with the first entry (earliest date and time, and of
     * two at the same time the one added first).
     */
    @Query(
        """
        SELECT measurement.*,
            latest.id AS latest_id,
            latest.measurement_id AS latest_measurement_id,
            latest.date_time AS latest_date_time,
            latest.value AS latest_value,
            latest.comment AS latest_comment,
            previous.id AS previous_id,
            previous.measurement_id AS previous_measurement_id,
            previous.date_time AS previous_date_time,
            previous.value AS previous_value,
            previous.comment AS previous_comment,
            earliest.id AS earliest_id,
            earliest.measurement_id AS earliest_measurement_id,
            earliest.date_time AS earliest_date_time,
            earliest.value AS earliest_value,
            earliest.comment AS earliest_comment
        FROM measurement
        LEFT JOIN measurement_entry AS latest ON latest.id = (
            SELECT newest.id FROM measurement_entry AS newest
            WHERE newest.measurement_id = measurement.id
            ORDER BY newest.date_time DESC, newest.id DESC
            LIMIT 1
        )
        LEFT JOIN measurement_entry AS previous ON previous.id = (
            SELECT newer.id FROM measurement_entry AS newer
            WHERE newer.measurement_id = measurement.id
            ORDER BY newer.date_time DESC, newer.id DESC
            LIMIT 1 OFFSET 1
        )
        LEFT JOIN measurement_entry AS earliest ON earliest.id = (
            SELECT oldest.id FROM measurement_entry AS oldest
            WHERE oldest.measurement_id = measurement.id
            ORDER BY oldest.date_time ASC, oldest.id ASC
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

    /**
     * Sets the goal of one measurement (BDY-02); returns the number of rows changed, 0 when there is no such one. With
     * a [value] (a specific value) the start value becomes the value of the measurement's latest entry (latest date and
     * time, then the one added last, as everywhere), or NULL without entries; without one it is cleared. One
     * statement, so the latest entry is read and the goal written atomically: an entry saved at the same time is
     * either before both or after both.
     */
    @Query(
        "UPDATE measurement SET goal_kind = :kind, goal_value = :value, goal_start = CASE WHEN :value IS NULL " +
            "THEN NULL ELSE (SELECT e.value FROM measurement_entry e WHERE e.measurement_id = :id " +
            "ORDER BY e.date_time DESC, e.id DESC LIMIT 1) END WHERE id = :id",
    )
    abstract suspend fun setGoal(
        id: Long,
        kind: String,
        value: Double?,
    ): Int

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
