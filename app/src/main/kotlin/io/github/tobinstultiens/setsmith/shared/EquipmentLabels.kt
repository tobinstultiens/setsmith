package io.github.tobinstultiens.setsmith.shared

import androidx.annotation.StringRes
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment

/** The name of a kind of equipment (EQP-01) as every screen shows it: "Dumbbell", "Kettlebell". */
@StringRes
fun equipmentLabel(equipment: Equipment): Int =
    when (equipment) {
        Equipment.DUMBBELL -> R.string.equipment_dumbbell
        Equipment.BARBELL -> R.string.equipment_barbell
        Equipment.MACHINE -> R.string.equipment_machine
        Equipment.CABLE -> R.string.equipment_cable
        Equipment.BODYWEIGHT -> R.string.equipment_bodyweight
        Equipment.KETTLEBELL -> R.string.equipment_kettlebell
    }
