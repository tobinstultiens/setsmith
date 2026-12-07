package io.github.tobinstultiens.setsmith.core.domain.settings

import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentFilter
import kotlinx.coroutines.flow.Flow

/**
 * The exercise picker's display option (EXR-03) and its chosen equipment (EQP-03). Every [SettingsRepository] has
 * them: [SettingsRepository] extends this interface, which only exists so that interface stays within the size limit;
 * they are stored, backed up and restored with the other settings.
 */
interface PickerSettings {
    /** Whether the picker shows each exercise's workout count and last-used date under its name; false until stored. */
    val showExerciseUsage: Flow<Boolean>

    suspend fun setShowExerciseUsage(show: Boolean)

    /**
     * The equipment chips chosen in the picker (EQP-03), shared by every way the picker is opened and kept until the
     * user changes them; "All" ([EquipmentFilter.ALL]) until stored.
     */
    val pickerEquipment: Flow<EquipmentFilter>

    suspend fun setPickerEquipment(filter: EquipmentFilter)
}
