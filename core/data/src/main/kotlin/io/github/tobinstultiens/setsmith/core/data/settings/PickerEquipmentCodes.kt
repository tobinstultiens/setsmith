package io.github.tobinstultiens.setsmith.core.data.settings

import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentFilter

/**
 * How the picker's chosen equipment (EQP-03) is stored in the settings: the chips' codes, written out here so that
 * renaming or reordering an [EquipmentChoice] does not change stored data, joined by commas in the chips' order;
 * empty for "All". A code this version does not know (written by a newer one) is skipped.
 */
internal object PickerEquipmentCodes {
    private val codes =
        mapOf(
            EquipmentChoice.DUMBBELL to "dumbbell",
            EquipmentChoice.BARBELL to "barbell",
            EquipmentChoice.MACHINE to "machine",
            EquipmentChoice.CABLE to "cable",
            EquipmentChoice.BODYWEIGHT to "bodyweight",
            EquipmentChoice.KETTLEBELL to "kettlebell",
            EquipmentChoice.OTHER to "other",
        )
    private val byCode = codes.entries.associate { (choice, code) -> code to choice }

    fun encode(filter: EquipmentFilter): String =
        EquipmentChoice.entries.filter { it in filter.chosen }.joinToString(",") { codes.getValue(it) }

    fun decode(stored: String?): EquipmentFilter =
        EquipmentFilter(
            stored
                .orEmpty()
                .split(",")
                .mapNotNull { byCode[it.trim()] }
                .toSet(),
        )
}
