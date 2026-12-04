package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The colours of a row need real bitmaps, so Robolectric runs this with native graphics. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class SetRowImageTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `a row with an error is tinted red in light and dark, a plain row is not`() {
        val surfaces = mutableMapOf<ThemeMode, Int>()
        val modes = listOf(ThemeMode.LIGHT, ThemeMode.DARK)
        composeRule.setContent {
            Column {
                for (mode in modes) {
                    SetsmithTheme(themeMode = mode) {
                        surfaces[mode] = MaterialTheme.colorScheme.surface.toArgb()
                        SetRow(1, "100 kg x 5", {}, Modifier.width(320.dp).testTag("plain-$mode"))
                        SetRow(
                            number = 2,
                            summary = "- x -",
                            onClick = {},
                            modifier = Modifier.width(320.dp).testTag("error-$mode"),
                            comment = "A value is missing",
                            isError = true,
                        )
                    }
                }
            }
        }

        for (mode in modes) {
            val surface = surfaces.getValue(mode)
            assertEquals("plain row, $mode", surface, cornerOf("plain-$mode"))
            val tinted = cornerOf("error-$mode")
            assertNotEquals("error row, $mode", surface, tinted)
            val red = (tinted shr RED_SHIFT) and CHANNEL
            val green = (tinted shr GREEN_SHIFT) and CHANNEL
            assertTrue("the error tint leans red, $mode", red > green)
        }
    }

    /** The colour just inside the top left corner of the row tagged [tag], away from its text and divider. */
    private fun cornerOf(tag: String): Int {
        val image = composeRule.onNodeWithTag(tag).captureToImage()
        val pixels = IntArray(image.width * image.height)
        image.readPixels(pixels)
        return pixels[2 * image.width + 2]
    }

    private companion object {
        const val RED_SHIFT = 16
        const val GREEN_SHIFT = 8
        const val CHANNEL = 0xFF
    }
}
