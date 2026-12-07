package io.github.tobinstultiens.setsmith.shared

import androidx.annotation.StringRes
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment

/** The string resource with the name of this kind of equipment (EQP-01), for every screen that shows it. */
@StringRes
fun Equipment.label(): Int =
    when (this) {
        Equipment.DUMBBELL -> R.string.equipment_dumbbell
        Equipment.BARBELL -> R.string.equipment_barbell
        Equipment.MACHINE -> R.string.equipment_machine
        Equipment.CABLE -> R.string.equipment_cable
        Equipment.BODYWEIGHT -> R.string.equipment_bodyweight
        Equipment.KETTLEBELL -> R.string.equipment_kettlebell
    }
