package io.github.tobinstultiens.setsmith.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/*
 * One accent colour (teal) on neutral surfaces. The scheme is fixed: no dynamic wallpaper colours,
 * so the app looks the same on every device. Values and contrast ratios are listed in docs/style-guide.md.
 */

internal val LightColorScheme =
    lightColorScheme(
        primary = Color(0xFF00695C),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD5EBE7),
        onPrimaryContainer = Color(0xFF00201B),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF1B1F1F),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF1B1F1F),
        surfaceVariant = Color(0xFFF1F4F4),
        onSurfaceVariant = Color(0xFF475252),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFFFFFF),
        surfaceContainer = Color(0xFFFFFFFF),
        surfaceContainerHigh = Color(0xFFF1F4F4),
        surfaceContainerHighest = Color(0xFFF1F4F4),
        outline = Color(0xFF6F7979),
        outlineVariant = Color(0xFFD0D7D7),
        error = Color(0xFFB3261E),
        onError = Color(0xFFFFFFFF),
    )

internal val DarkColorScheme =
    darkColorScheme(
        primary = Color(0xFF4DB6AC),
        onPrimary = Color(0xFF00201B),
        primaryContainer = Color(0xFF1F3B38),
        onPrimaryContainer = Color(0xFFD5EBE7),
        background = Color(0xFF121515),
        onBackground = Color(0xFFE2E6E6),
        surface = Color(0xFF121515),
        onSurface = Color(0xFFE2E6E6),
        surfaceVariant = Color(0xFF1E2323),
        onSurfaceVariant = Color(0xFFB4BEBE),
        surfaceContainerLowest = Color(0xFF121515),
        surfaceContainerLow = Color(0xFF121515),
        surfaceContainer = Color(0xFF121515),
        surfaceContainerHigh = Color(0xFF1E2323),
        surfaceContainerHighest = Color(0xFF1E2323),
        outline = Color(0xFF8A9494),
        outlineVariant = Color(0xFF3A4343),
        error = Color(0xFFF2B8B5),
        onError = Color(0xFF601410),
    )

/*
 * Success (BDY-02: a change that goes the way of a body measurement's goal). Material 3 has no slot for it, so it is
 * provided next to the colour scheme by SetsmithTheme. Contrast on the background: 5.1 (light) and 9.4 (dark).
 */
internal val LightSuccess = Color(0xFF2E7D32)
internal val DarkSuccess = Color(0xFF81C995)

/*
 * Planned (EFF-06: the values of a planned set, a set a routine put on the day that is not done yet): a grey visibly
 * lighter than onSurfaceVariant (darker in the dark theme), so planned rows read as grey next to done ones. Contrast
 * on surface 4.95 (light) and 5.90 (dark), on the drop tint 4.7 and 5.5. Too low on the selected tint
 * (primaryContainer), so a planned row chosen by hand is drawn in onSurfaceVariant (6.50 and 6.35). The dark value is
 * the mock-up's planned grey; the light one is darker than the mock-up's, which has 3.1 on white.
 */
internal val LightPlanned = Color(0xFF687272)
internal val DarkPlanned = Color(0xFF8A9494)
