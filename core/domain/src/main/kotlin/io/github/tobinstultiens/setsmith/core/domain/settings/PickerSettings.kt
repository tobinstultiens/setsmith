package io.github.tobinstultiens.setsmith.core.domain.settings

import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentFilter
import kotlinx.coroutines.flow.Flow

/**
 * The exercise picker's display option (EXR-03), its chosen equipment (EQP-03) and what its title menu showed last
 * (LOG-12). Every [SettingsRepository] has them: [SettingsRepository] extends this interface, which only exists so
 * that interface stays within the size limit; they are stored, backed up and restored with the other settings.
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

    /**
     * The routine chosen last in the title menu of the picker that adds to a day (LOG-12), where the next such picker
     * starts; null for "All exercises", which it also is until something was chosen. The id may be that of a routine
     * deleted since. Separate from [RoutineSettings.lastRoutineId], the Routines screen's.
     */
    val pickerRoutineId: Flow<Long?>

    suspend fun setPickerRoutineId(id: Long?)
}
