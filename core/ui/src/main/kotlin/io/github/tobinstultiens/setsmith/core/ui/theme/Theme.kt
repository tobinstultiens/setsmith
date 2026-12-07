package io.github.tobinstultiens.setsmith.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode

/** Whether [mode] resolves to the dark scheme, given whether the device itself is in dark mode. */
fun ThemeMode.isDark(systemInDarkTheme: Boolean): Boolean =
    when (this) {
        ThemeMode.SYSTEM -> systemInDarkTheme
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

private val LocalSuccessColor = staticCompositionLocalOf { LightSuccess }

/**
 * The success colour of the current theme (green: a body measurement moving the way of its goal, BDY-02), the
 * counterpart of `MaterialTheme.colorScheme.error`. Never the only carrier of meaning.
 */
val successColor: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalSuccessColor.current

private val LocalPlannedColor = staticCompositionLocalOf { LightPlanned }

/**
 * The text colour of a planned set's values in the current theme (EFF-06): a grey lighter than `onSurfaceVariant`,
 * for rows on `surface` or the drop tint. Never the only sign of a planned set: its values are also in italics.
 */
val plannedColor: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalPlannedColor.current

private val LocalDrawerScrim = staticCompositionLocalOf { LightDrawerScrim }

/** The colour drawn over the page behind the open navigation drawer: black at 32 % (light) or 60 % (dark). */
val drawerScrimColor: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalDrawerScrim.current

private val LocalDrawerSelectedOutline = staticCompositionLocalOf { LightDrawerSelectedOutline }

/** The 1 dp outline of the selected drawer row: the accent in the dark theme, transparent in the light one. */
val drawerSelectedOutlineColor: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalDrawerSelectedOutline.current

/** The app theme: Material 3 with the fixed Setsmith colour scheme, light or dark per [themeMode]. */
@Composable
fun SetsmithTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = themeMode.isDark(isSystemInDarkTheme())
    CompositionLocalProvider(
        LocalSuccessColor provides if (dark) DarkSuccess else LightSuccess,
        LocalPlannedColor provides if (dark) DarkPlanned else LightPlanned,
        LocalDrawerScrim provides if (dark) DarkDrawerScrim else LightDrawerScrim,
        LocalDrawerSelectedOutline provides if (dark) DarkDrawerSelectedOutline else LightDrawerSelectedOutline,
    ) {
        MaterialTheme(
            colorScheme = if (dark) DarkColorScheme else LightColorScheme,
            typography = SetsmithTypography,
            content = content,
        )
    }
}
