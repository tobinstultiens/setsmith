package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.model.Plate
import io.github.tobinstultiens.setsmith.core.domain.repository.PlateRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem

/**
 * The [PlateRepository] the app gets: [plates], plus a reschedule of the automatic backup (DAT-02) after every write
 * that changed something, as the plates are part of the user's data (see [BackupSchedulingWorkoutRepository]). A
 * refused write changed nothing and schedules nothing. Restoring the defaults always schedules.
 *
 * Reads (`observe...`) pass through unchanged; a test fails if a new write is not overridden here. Scheduling never
 * makes a change fail: the change is stored first, and a scheduling error is only logged.
 */
internal class BackupSchedulingPlateRepository(
    private val plates: PlateRepository,
    private val scheduler: AutomaticBackupScheduler,
) : PlateRepository by plates {
    override suspend fun addPlate(plate: Plate): Long? =
        plates.addPlate(plate).also { if (it != null) scheduler.scheduleAfterChangeQuietly() }

    override suspend fun updatePlate(plate: Plate): Boolean =
        plates.updatePlate(plate).also { if (it) scheduler.scheduleAfterChangeQuietly() }

    override suspend fun deletePlate(id: Long): Boolean =
        plates.deletePlate(id).also { if (it) scheduler.scheduleAfterChangeQuietly() }

    override suspend fun restoreDefaults(unit: UnitSystem) {
        plates.restoreDefaults(unit)
        scheduler.scheduleAfterChangeQuietly()
    }
}
