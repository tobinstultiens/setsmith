package io.github.tobinstultiens.setsmith.core.domain.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [SettingsRepository] for tests in any module. */
class FakeSettingsRepository(
    initialThemeMode: ThemeMode = ThemeMode.Default,
    initialUnitSystem: UnitSystem = UnitSystem.Default,
    initialHomeDisplayOptions: HomeDisplayOptions = HomeDisplayOptions.Default,
    initialSkipEmptyDays: Boolean = false,
) : SettingsRepository {
    private val theme = MutableStateFlow(initialThemeMode)
    private val units = MutableStateFlow(initialUnitSystem)
    private val homeOptions = MutableStateFlow(initialHomeDisplayOptions)
    private val skipEmpty = MutableStateFlow(initialSkipEmptyDays)

    override val themeMode: Flow<ThemeMode> = theme

    override suspend fun setThemeMode(mode: ThemeMode) {
        theme.value = mode
    }

    override val unitSystem: Flow<UnitSystem> = units

    override suspend fun setUnitSystem(unitSystem: UnitSystem) {
        units.value = unitSystem
    }

    override val homeDisplayOptions: Flow<HomeDisplayOptions> = homeOptions

    override suspend fun setHomeDisplayOptions(options: HomeDisplayOptions) {
        homeOptions.value = options
    }

    override val skipEmptyDays: Flow<Boolean> = skipEmpty

    override suspend fun setSkipEmptyDays(skip: Boolean) {
        skipEmpty.value = skip
    }
}
