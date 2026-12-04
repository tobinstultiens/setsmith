package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.model.Measurement
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.repository.MeasurementRepository

/**
 * The [MeasurementRepository] the app gets: [measurements], plus a reschedule of the automatic backup (DAT-02) after
 * every write, as the body tracker's measurements, entries and goals are part of the user's data (see
 * [BackupSchedulingWorkoutRepository]). A goal the repository refuses changed nothing and schedules nothing.
 *
 * Reads (`observe...`, `get...`) pass through unchanged; a test fails if a new write is not overridden here. Scheduling
 * never makes a change fail: the change is stored first, and a scheduling error is only logged.
 */
internal class BackupSchedulingMeasurementRepository(
    private val measurements: MeasurementRepository,
    private val scheduler: AutomaticBackupScheduler,
) : MeasurementRepository by measurements {
    override suspend fun addMeasurement(
        name: String,
        unit: MeasurementUnit,
        customUnit: String,
    ): Measurement = measurements.addMeasurement(name, unit, customUnit).also { scheduler.scheduleAfterChangeQuietly() }

    override suspend fun setMeasurementEnabled(
        id: Long,
        enabled: Boolean,
    ) {
        measurements.setMeasurementEnabled(id, enabled)
        scheduler.scheduleAfterChangeQuietly()
    }

    override suspend fun reorderMeasurements(ids: List<Long>) {
        measurements.reorderMeasurements(ids)
        scheduler.scheduleAfterChangeQuietly()
    }

    override suspend fun resetMeasurement(id: Long) {
        measurements.resetMeasurement(id)
        scheduler.scheduleAfterChangeQuietly()
    }

    override suspend fun setGoal(
        id: Long,
        goal: MeasurementGoal,
    ): Boolean = measurements.setGoal(id, goal).also { if (it) scheduler.scheduleAfterChangeQuietly() }

    override suspend fun saveEntry(entry: MeasurementEntry): Long =
        measurements.saveEntry(entry).also { scheduler.scheduleAfterChangeQuietly() }

    override suspend fun deleteEntry(id: Long) {
        measurements.deleteEntry(id)
        scheduler.scheduleAfterChangeQuietly()
    }
}
