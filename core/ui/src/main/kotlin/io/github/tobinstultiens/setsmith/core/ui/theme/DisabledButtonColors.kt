package io.github.tobinstultiens.setsmith.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/*
 * The colours of a disabled button, one rule for the shared buttons (PrimaryActionRow, the tonal "Log all", the bottom
 * bar of the tick lists). Material's own defaults (`onSurface` at 12 % for the container, at 38 % for the label) give
 * the label only 2.3:1 (light) and 2.9:1 (dark) on the container. The container stays at 12 %; the label is `onSurface`
 * at 65 %, which has 4.7:1 (light) and 5.6:1 (dark) on it and still reads as dimmed next to the enabled label (10 to 16:1).
 */
internal const val DISABLED_CONTAINER_ALPHA = 0.12f
internal const val DISABLED_CONTENT_ALPHA = 0.65f

internal fun ColorScheme.disabledButtonContainer(): Color = onSurface.copy(alpha = DISABLED_CONTAINER_ALPHA)

internal fun ColorScheme.disabledButtonContent(): Color = onSurface.copy(alpha = DISABLED_CONTENT_ALPHA)

/** The container of a disabled button in the current theme: `onSurface` at 12 %. */
val disabledButtonContainerColor: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.disabledButtonContainer()

/** The label (and icon) colour of a disabled button in the current theme: `onSurface` at 65 %, 4.5:1 or better on the container. */
val disabledButtonContentColor: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.disabledButtonContent()
