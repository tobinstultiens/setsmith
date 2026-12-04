package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import io.github.tobinstultiens.setsmith.core.data.db.PlateUnitCodes
import io.github.tobinstultiens.setsmith.core.data.db.entity.PlateEntity
import io.github.tobinstultiens.setsmith.core.domain.calc.DefaultPlates
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateRules
import io.github.tobinstultiens.setsmith.core.domain.model.Plate
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.flow.Flow

/**
 * The plates of the plate calculator (TLS-03). The writes the app makes ([insertIfValid], [updateIfValid],
 * [deleteCustom], [restoreDefaults]) each run in one write transaction; Room runs write transactions one at a time, so
 * the plates a write checks [PlateRules] against cannot change before it writes, and two writes cannot both store the
 * same weight. Every write that adds a plate or changes a weight renumbers the positions of its unit heaviest first.
 */
@Dao
internal interface PlateDao {
    /** Every plate, kilograms then pounds, each heaviest first; emits again whenever plates change. */
    @Query("SELECT * FROM plate ORDER BY unit, position, id")
    fun observeAll(): Flow<List<PlateEntity>>

    @Query("SELECT * FROM plate ORDER BY unit, position, id")
    suspend fun getAll(): List<PlateEntity>

    @Query("SELECT * FROM plate WHERE id = :id")
    suspend fun getById(id: Long): PlateEntity?

    // Single statements; the app calls the transactions below.

    @Insert
    suspend fun insert(plate: PlateEntity): Long

    /** Writes the weight, colour, quantity and switch of the plate [id]; the number of rows written. */
    @Query(
        """
        UPDATE plate SET weight = :weight, color = :color, quantity = :quantity, is_enabled = :isEnabled
        WHERE id = :id
        """,
    )
    suspend fun setValues(
        id: Long,
        weight: Double,
        color: Int,
        quantity: Int,
        isEnabled: Boolean,
    ): Int

    @Query("DELETE FROM plate WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("DELETE FROM plate WHERE unit = :unit")
    suspend fun deleteUnit(unit: String)

    /** Gives the plates of [unit] positions 0, 1, 2, ... heaviest first (equal weights by id). */
    @Query(
        """
        UPDATE plate SET position = (
            SELECT COUNT(*) FROM plate AS heavier
            WHERE heavier.unit = plate.unit
                AND (heavier.weight > plate.weight OR (heavier.weight = plate.weight AND heavier.id < plate.id))
        )
        WHERE unit = :unit
        """,
    )
    suspend fun renumber(unit: String)

    // Transactions.

    /** Stores [plate] as a custom plate and returns its id; null if [PlateRules.error] refuses it. */
    @Transaction
    suspend fun insertIfValid(plate: Plate): Long? {
        val custom = PlateRules.normalized(plate.copy(id = 0, isDefault = false))
        if (PlateRules.error(custom, known()) != null) return null
        val id = insert(custom.toEntity())
        renumber(PlateUnitCodes.of(custom.unit))
        return id
    }

    /**
     * Writes the weight, colour, quantity and switch of [plate] over the stored plate with its id (its unit and
     * default flag stay); false if it is gone, of a unit this version does not know, or [PlateRules.error] refuses it.
     */
    @Transaction
    suspend fun updateIfValid(plate: Plate): Boolean {
        val current = getById(plate.id)?.toDomainOrNull() ?: return false
        val changed = PlateRules.normalized(plate.copy(unit = current.unit, isDefault = current.isDefault))
        val allowed = PlateRules.error(changed, known(), currentColor = current.color) == null
        if (allowed) {
            setValues(changed.id, changed.weight, changed.color, changed.quantity, changed.isEnabled)
            if (changed.weight != current.weight) renumber(PlateUnitCodes.of(current.unit))
        }
        return allowed
    }

    /** Deletes the plate [id] if it is a custom plate; false if it is gone or a default plate. */
    @Transaction
    suspend fun deleteCustom(id: Long): Boolean {
        val current = getById(id)?.takeUnless { it.isDefault } ?: return false
        deleteById(id)
        renumber(current.unit)
        return true
    }

    /** Replaces every plate of [unit] with the default set of [unit]. */
    @Transaction
    suspend fun restoreDefaults(unit: UnitSystem) {
        deleteUnit(PlateUnitCodes.of(unit))
        DefaultPlates.platesOf(unit).forEach { insert(it.toEntity()) }
    }
}

/** The stored plates of the units this version knows. */
private suspend fun PlateDao.known(): List<Plate> = getAll().mapNotNull { it.toDomainOrNull() }

internal fun Plate.toEntity() =
    PlateEntity(
        id = id,
        weight = weight,
        unit = PlateUnitCodes.of(unit),
        color = color,
        quantity = quantity,
        isEnabled = isEnabled,
        position = position,
        isDefault = isDefault,
    )

/** The plate of the row, or null if its unit code is one this version does not know. */
internal fun PlateEntity.toDomainOrNull(): Plate? =
    PlateUnitCodes.unitOrNull(unit)?.let { system ->
        Plate(
            id = id,
            weight = weight,
            unit = system,
            color = color,
            quantity = quantity,
            isEnabled = isEnabled,
            position = position,
            isDefault = isDefault,
        )
    }
