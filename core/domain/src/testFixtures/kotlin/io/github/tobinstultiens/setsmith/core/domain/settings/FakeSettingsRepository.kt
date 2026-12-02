package io.github.tobinstultiens.setsmith.core.domain.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [SettingsRepository] for tests in any module. */
class FakeSettingsRepository(
    initialThemeMode: ThemeMode = ThemeMode.Default,
) : SettingsRepository {
    private val theme = MutableStateFlow(initialThemeMode)

    override val themeMode: Flow<ThemeMode> = theme

    override suspend fun setThemeMode(mode: ThemeMode) {
        theme.value = mode
    }
}
