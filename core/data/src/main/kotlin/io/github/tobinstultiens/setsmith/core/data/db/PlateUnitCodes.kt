package io.github.tobinstultiens.setsmith.core.data.db

import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem

/**
 * The text stored for the unit of a plate (TLS-03), written out like [StorageCodes] so renaming a constant cannot
 * change what is stored. Changing an existing code needs a migration.
 */
internal object PlateUnitCodes {
    fun of(unit: UnitSystem): String =
        when (unit) {
            UnitSystem.METRIC -> "kg"
            UnitSystem.IMPERIAL -> "lb"
        }

    /**
     * The unit stored as [code], or null for a code this version does not know (a backup of a later version): such a
     * plate is left out of the lists and the calculator instead of failing them.
     */
    fun unitOrNull(code: String): UnitSystem? = UnitSystem.entries.firstOrNull { of(it) == code }
}
