package io.github.tobinstultiens.setsmith.core.domain.settings

import kotlinx.coroutines.flow.Flow

/**
 * The exercise picker's display option (EXR-03). Every [SettingsRepository] has it: [SettingsRepository] extends this
 * interface, which only exists so that interface stays within the size limit; it is stored, backed up and restored
 * with the other settings.
 */
interface PickerSettings {
    /** Whether the picker shows each exercise's workout count and last-used date under its name; false until stored. */
    val showExerciseUsage: Flow<Boolean>

    suspend fun setShowExerciseUsage(show: Boolean)
}
