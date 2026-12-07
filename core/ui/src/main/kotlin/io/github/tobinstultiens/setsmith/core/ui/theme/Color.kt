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
        surfaceContainer = Color(0xFF2B3232),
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

/*
 * Menus and the drawer (issue 149). Every dropdown menu takes `surfaceContainer`, and the navigation drawer's sheet
 * does too. In the dark scheme that is #2B3232, a step above the page (1.40:1 against #121515; it was the page's own
 * colour before), with text at 10.4:1, secondary text at 6.9:1 and the accent at 5.4:1 on it. The light scheme is as
 * before (white). The scrim behind the drawer is black at 32 % in the light theme, as before, and at 60 % in the dark
 * theme, where the page is already near black and 32 % hardly changed it.
 */
internal val LightDrawerScrim = Color.Black.copy(alpha = 0.32f)
internal val DarkDrawerScrim = Color.Black.copy(alpha = 0.60f)

/*
 * The selected row of the drawer is tinted with `primaryContainer`, which is 1.52:1 against the old dark sheet but only
 * 1.08:1 against the lighter one, and darker or lighter tints cannot reach 1.5:1 and keep the accent label at 4.5:1. So
 * in the dark theme the row also has a 1 dp outline in the accent (5.4:1 against the sheet). Light has none, as before.
 */
internal val LightDrawerSelectedOutline = Color.Transparent
internal val DarkDrawerSelectedOutline = Color(0xFF4DB6AC)
