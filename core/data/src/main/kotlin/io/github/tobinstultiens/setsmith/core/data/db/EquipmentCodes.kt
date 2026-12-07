package io.github.tobinstultiens.setsmith.core.data.db

import io.github.tobinstultiens.setsmith.core.domain.model.Equipment

/**
 * How an exercise's equipment (EQP-01) is stored in its `equipment` column (schema version 18): the codes of the set,
 * joined by commas, in the fixed order of [ORDER], without spaces; the empty text for none ("Other"). So one set has
 * exactly one stored text, and a new installation (the seed) and an updated one (`Migration17To18`, which writes the
 * same codes in the same order) end with the same rows.
 *
 * The codes are written out like [StorageCodes], so renaming or reordering a constant of [Equipment] cannot change what
 * is stored. Changing an existing code, or the order, needs a migration.
 */
internal object EquipmentCodes {
    private const val SEPARATOR = ","

    /** Every code, in the order a stored text lists them. */
    private val ORDER: List<String> = listOf("dumbbell", "barbell", "machine", "cable", "bodyweight", "kettlebell")

    fun of(equipment: Equipment): String =
        when (equipment) {
            Equipment.DUMBBELL -> "dumbbell"
            Equipment.BARBELL -> "barbell"
            Equipment.MACHINE -> "machine"
            Equipment.CABLE -> "cable"
            Equipment.BODYWEIGHT -> "bodyweight"
            Equipment.KETTLEBELL -> "kettlebell"
        }

    /** The stored text of [equipment]: its codes in [ORDER], joined by commas; empty for none. */
    fun encode(equipment: Set<Equipment>): String {
        val codes = equipment.map(::of).toSet()
        return ORDER.filter { it in codes }.joinToString(SEPARATOR)
    }

    /**
     * The equipment stored as [text]. A code this version does not know is left out instead of failing the exercise
     * list; a restore never installs a database of a later version, so only a file not written by this app has one.
     */
    fun decode(text: String): Set<Equipment> {
        if (text.isEmpty()) return emptySet()
        val codes = text.split(SEPARATOR).toSet()
        return Equipment.entries.filter { of(it) in codes }.toSet()
    }
}
