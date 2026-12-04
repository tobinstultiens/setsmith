package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.DefaultPlates
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateRules
import io.github.tobinstultiens.setsmith.core.domain.model.Plate
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.flow.Flow

/**
 * The plates of the plate calculator (TLS-03), a set in kilograms and one in pounds. Plates are the user's data:
 * every write reschedules the automatic backup (DAT-02), and they are in the backup. Deleting workout history leaves
 * them alone. All functions are main-safe.
 *
 * Each write checks [PlateRules] against the stored plates and writes in one transaction, so two writes at the same
 * time cannot both store the same weight. The plates of a unit are kept heaviest first: their positions are
 * renumbered in the transaction of every write that adds a plate or changes a weight.
 */
interface PlateRepository {
    /** Every plate of both units, each unit heaviest first (kilograms, then pounds); emits again when they change. */
    fun observePlates(): Flow<List<Plate>>

    /**
     * Stores [plate] as a custom plate of its unit (its id, position and default flag ignored) and returns its new
     * id; null when nothing was stored because [PlateRules.error] refuses it.
     */
    suspend fun addPlate(plate: Plate): Long?

    /**
     * Stores the weight, colour, quantity and switch of [plate] over the plate with its id; its unit and whether it is
     * a default plate stay as stored. False when nothing was stored: no such plate, or [PlateRules.error] refuses it.
     */
    suspend fun updatePlate(plate: Plate): Boolean

    /** Deletes the custom plate [id]; false when there is none or it is a default plate (those are switched off). */
    suspend fun deletePlate(id: Long): Boolean

    /**
     * Puts the plates of [unit] back to [DefaultPlates]: in one transaction every plate of [unit] is deleted (custom
     * plates and changed default plates alike) and the default set is stored again, switched on, with the default
     * weights, colours and quantities. The other unit is not touched.
     */
    suspend fun restoreDefaults(unit: UnitSystem)
}
