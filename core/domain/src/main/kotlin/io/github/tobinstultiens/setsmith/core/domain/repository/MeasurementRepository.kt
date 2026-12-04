package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.model.Measurement
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.model.TrackedMeasurement
import kotlinx.coroutines.flow.Flow

/**
 * Body tracker measurements and their entries. Entry values are in the stored unit (see
 * [MeasurementEntry.value]). Reads emit again whenever the data changes. All functions are main-safe.
 */
interface MeasurementRepository {
    /** Every measurement, enabled or not, in the user's order. */
    fun observeMeasurements(): Flow<List<Measurement>>

    /** The enabled measurements in the user's order, each with its latest entry. */
    fun observeTrackedMeasurements(): Flow<List<TrackedMeasurement>>

    /**
     * Stores a new, enabled measurement after all existing ones and returns it as stored.
     * [customUnit] is kept only for [MeasurementUnit.CUSTOM].
     */
    suspend fun addMeasurement(
        name: String,
        unit: MeasurementUnit,
        customUnit: String = "",
    ): Measurement

    /** Shows or hides the measurement in the body tracker. Its entries are kept either way. */
    suspend fun setMeasurementEnabled(
        id: Long,
        enabled: Boolean,
    )

    /**
     * Puts the measurements in the order of [ids], first to last, in one transaction. Measurements
     * not in [ids] keep their place value.
     */
    suspend fun reorderMeasurements(ids: List<Long>)

    /** Deletes all entries of the measurement; the measurement itself stays. */
    suspend fun resetMeasurement(id: Long)

    /**
     * Sets the goal of the measurement [id] (BDY-02), replacing the one it had; [MeasurementGoal.None] clears it. A
     * specific value is in the stored unit; its start value is not taken from [goal] but recorded here, in the same
     * transaction as the write: the value of the measurement's latest entry (latest date and time, then the last
     * added), or null without entries. Every save of a specific value records a fresh one, also when the value is
     * unchanged; the other kinds store none. Returns false, and stores nothing, when there is no such measurement or
     * the goal is not valid (`MeasurementGoalRules.isValid`).
     */
    suspend fun setGoal(
        id: Long,
        goal: MeasurementGoal,
    ): Boolean

    /** The entries of one measurement, newest first (latest date and time, then latest added). */
    fun observeEntries(measurementId: Long): Flow<List<MeasurementEntry>>

    /** The entry with [id], or null if there is none. */
    suspend fun getEntry(id: Long): MeasurementEntry?

    /**
     * Stores [entry]: adds it when its id is 0 and returns the new id, otherwise replaces the
     * entry with that id and returns the id.
     */
    suspend fun saveEntry(entry: MeasurementEntry): Long

    /** Deletes the entry, if it exists. */
    suspend fun deleteEntry(id: Long)
}
