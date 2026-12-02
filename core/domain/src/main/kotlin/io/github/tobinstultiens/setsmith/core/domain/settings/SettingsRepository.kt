package io.github.tobinstultiens.setsmith.core.domain.settings

import kotlinx.coroutines.flow.Flow

/** App-wide preferences. Reads that can change return a [Flow]; writes are main-safe. */
interface SettingsRepository {
    /** The stored theme choice; [ThemeMode.Default] until one is stored. */
    val themeMode: Flow<ThemeMode>

    suspend fun setThemeMode(mode: ThemeMode)
}
