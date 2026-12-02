package io.github.tobinstultiens.setsmith.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode

/** Whether [mode] resolves to the dark scheme, given whether the device itself is in dark mode. */
fun ThemeMode.isDark(systemInDarkTheme: Boolean): Boolean =
    when (this) {
        ThemeMode.SYSTEM -> systemInDarkTheme
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

/** The app theme: Material 3 with the fixed Setsmith colour scheme, light or dark per [themeMode]. */
@Composable
fun SetsmithTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = themeMode.isDark(isSystemInDarkTheme())
    MaterialTheme(
        colorScheme = if (dark) DarkColorScheme else LightColorScheme,
        typography = SetsmithTypography,
        content = content,
    )
}
