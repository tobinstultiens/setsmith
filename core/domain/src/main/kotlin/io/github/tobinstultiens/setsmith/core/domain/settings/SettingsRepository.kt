package io.github.tobinstultiens.setsmith.core.domain.settings

import kotlinx.coroutines.flow.Flow

/** App-wide preferences. Reads that can change return a [Flow]; writes are main-safe. */
interface SettingsRepository {
    /** The stored theme choice; [ThemeMode.Default] until one is stored. */
    val themeMode: Flow<ThemeMode>

    suspend fun setThemeMode(mode: ThemeMode)

    /** The stored unit system; [UnitSystem.Default] until one is stored. */
    val unitSystem: Flow<UnitSystem>

    suspend fun setUnitSystem(unitSystem: UnitSystem)

    /** How the home screen lists a workout; [HomeDisplayOptions.Default] until options are stored. */
    val homeDisplayOptions: Flow<HomeDisplayOptions>

    suspend fun setHomeDisplayOptions(options: HomeDisplayOptions)

    /**
     * Whether swiping or tapping the arrows on the home screen jumps over days without a workout;
     * false until stored.
     */
    val skipEmptyDays: Flow<Boolean>

    suspend fun setSkipEmptyDays(skip: Boolean)
}
