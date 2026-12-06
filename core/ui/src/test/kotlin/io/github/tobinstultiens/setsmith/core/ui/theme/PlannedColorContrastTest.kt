package io.github.tobinstultiens.setsmith.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The planned grey (EFF-06) is lighter than the secondary text (darker in the dark theme) and still has at least 4.5:1
 * contrast on the backgrounds a planned row is drawn on with it: `surface` and the drop tint. On the selected tint a
 * planned row uses `onSurfaceVariant`, which has enough there.
 */
class PlannedColorContrastTest {
    private fun contrast(
        a: Color,
        b: Color,
    ): Double {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05) / (dark + 0.05)
    }

    private fun dropTint(
        surfaceVariant: Color,
        surface: Color,
    ) = surfaceVariant.copy(alpha = 0.5f).compositeOver(surface)

    @Test
    fun `light planned grey is lighter than the secondary text and readable on its backgrounds`() {
        val scheme = LightColorScheme
        assertTrue(LightPlanned.luminance() > scheme.onSurfaceVariant.luminance())
        assertEquals(4.95, contrast(LightPlanned, scheme.surface), 0.02)
        assertTrue(contrast(LightPlanned, dropTint(scheme.surfaceVariant, scheme.surface)) >= 4.5)
        assertTrue(contrast(scheme.onSurfaceVariant, scheme.primaryContainer) >= 4.5)
    }

    @Test
    fun `dark planned grey is darker than the secondary text and readable on its backgrounds`() {
        val scheme = DarkColorScheme
        assertTrue(DarkPlanned.luminance() < scheme.onSurfaceVariant.luminance())
        assertEquals(5.90, contrast(DarkPlanned, scheme.surface), 0.02)
        assertTrue(contrast(DarkPlanned, dropTint(scheme.surfaceVariant, scheme.surface)) >= 4.5)
        assertTrue(contrast(scheme.onSurfaceVariant, scheme.primaryContainer) >= 4.5)
    }
}
