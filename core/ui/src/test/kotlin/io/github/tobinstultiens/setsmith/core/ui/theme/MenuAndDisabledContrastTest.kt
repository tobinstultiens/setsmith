package io.github.tobinstultiens.setsmith.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Issue 149: menus (Material's dropdown menu takes `surfaceContainer`) and the drawer's sheet stand out from the page
 * in the dark theme and keep readable text; the light theme is as before; a disabled button's label has 4.5:1.
 */
class MenuAndDisabledContrastTest {
    private fun contrast(
        a: Color,
        b: Color,
    ): Double {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05) / (dark + 0.05)
    }

    @Test
    fun `the dark menu surface is clearly apart from the page and its text is readable`() {
        val scheme = DarkColorScheme
        assertEquals(1.40, contrast(scheme.surfaceContainer, scheme.background), 0.02)
        assertTrue(contrast(scheme.surfaceContainer, scheme.background) >= 1.3)
        assertEquals(10.4, contrast(scheme.onSurface, scheme.surfaceContainer), 0.1)
        assertTrue(contrast(scheme.onSurfaceVariant, scheme.surfaceContainer) >= 4.5)
        assertTrue(contrast(scheme.primary, scheme.surfaceContainer) >= 4.5)
        assertTrue(contrast(scheme.error, scheme.surfaceContainer) >= 4.5)
    }

    @Test
    fun `the light menu surface is the page's white, as before`() {
        val scheme = LightColorScheme
        assertEquals(scheme.background, scheme.surfaceContainer)
        assertTrue(contrast(scheme.onSurface, scheme.surfaceContainer) >= 4.5)
    }

    @Test
    fun `the dark scrim darkens the page more than the light one and the sheet stands out from the dimmed page`() {
        assertEquals(0.32f, LightDrawerScrim.alpha, 0.01f)
        assertTrue(DarkDrawerScrim.alpha > LightDrawerScrim.alpha)
        val scheme = DarkColorScheme
        val dimmedPage = DarkDrawerScrim.compositeOver(scheme.background)
        assertTrue(contrast(scheme.surfaceContainer, dimmedPage) >= 1.5)
        assertTrue(contrast(scheme.surfaceContainer, scheme.background) > contrast(scheme.background, dimmedPage))
    }

    @Test
    fun `the selected drawer row has an accent outline in dark that stands out from the sheet, none in light`() {
        val scheme = DarkColorScheme
        assertEquals(scheme.primary, DarkDrawerSelectedOutline)
        assertTrue(contrast(DarkDrawerSelectedOutline, scheme.surfaceContainer) >= 3.0)
        assertEquals(Color.Transparent, LightDrawerSelectedOutline)
    }

    private fun assertDisabledReadable(scheme: ColorScheme) {
        val container = scheme.disabledButtonContainer().compositeOver(scheme.surface)
        val label = scheme.disabledButtonContent().compositeOver(container)
        assertTrue(contrast(label, container) >= 4.5)
        // Still dimmed next to an enabled label, so it reads as disabled.
        assertTrue(contrast(scheme.onSurface, container) > contrast(label, container) + 1.0)
        // And the container is a visible grey on the page, not the page itself.
        assertTrue(contrast(container, scheme.surface) > 1.2)
    }

    @Test
    fun `a disabled button's label has 4_5 to 1 on its container in both themes`() {
        assertDisabledReadable(LightColorScheme)
        assertDisabledReadable(DarkColorScheme)
    }
}
