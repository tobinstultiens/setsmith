package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The superset bar sits inside the block's rounded shape (it needs real bitmaps, so native graphics). */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class ExerciseBlockSupersetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val bar = Color(0xFF8E24AA)

    private fun setContent() {
        composeRule.setContent {
            SetsmithTheme {
                Column {
                    ExerciseBlock("Plain", Color.Red, Modifier.width(320.dp).testTag("plain")) { Text("80 kg") }
                    ExerciseBlock(
                        name = "In superset",
                        categoryColor = Color.Red,
                        modifier = Modifier.width(320.dp).testTag("superset"),
                        supersetColor = bar,
                    ) { Text("90 kg") }
                }
            }
        }
    }

    @Test
    fun `a superset block has the outline and the start edge of the dot and the name of a plain block`() {
        setContent()

        val plain = composeRule.onNodeWithTag("plain").fetchSemanticsNode().boundsInRoot
        val superset = composeRule.onNodeWithTag("superset").fetchSemanticsNode().boundsInRoot
        assertEquals("width", plain.width, superset.width, 0.5f)
        assertEquals("height", plain.height, superset.height, 0.5f)
        assertEquals("left", plain.left, superset.left, 0.5f)

        val plainName = composeRule.onNodeWithText("Plain").fetchSemanticsNode().boundsInRoot
        val supersetName = composeRule.onNodeWithText("In superset").fetchSemanticsNode().boundsInRoot
        assertEquals("name start", plainName.left - plain.left, supersetName.left - superset.left, 0.5f)
        val plainSets = composeRule.onNodeWithText("80 kg").fetchSemanticsNode().boundsInRoot
        val supersetSets = composeRule.onNodeWithText("90 kg").fetchSemanticsNode().boundsInRoot
        assertEquals("sets start", plainSets.left - plain.left, supersetSets.left - superset.left, 0.5f)
    }

    @Test
    fun `the bar follows the rounded corner and runs along the start edge`() {
        setContent()
        val density = composeRule.density.density

        val image = composeRule.onNodeWithTag("superset").captureToImage()
        val middle = image.height / 2
        // Along the edge the bar is there, 2 dp in; at the very corner the rounded shape cuts it off.
        assertEquals("bar", bar.toArgb(), pixel(image, (2 * density).toInt(), middle))
        assertNotEquals("corner", bar.toArgb(), pixel(image, 0, 0))
        assertNotEquals("past the bar", bar.toArgb(), pixel(image, (6 * density).toInt(), middle))

        val plain = composeRule.onNodeWithTag("plain").captureToImage()
        assertEquals("same corner", pixel(plain, 0, 0), pixel(image, 0, 0))
    }

    private fun pixel(
        image: androidx.compose.ui.graphics.ImageBitmap,
        x: Int,
        y: Int,
    ): Int {
        val buffer = IntArray(image.width * image.height)
        image.readPixels(buffer, 0, 0, image.width, image.height)
        return buffer[y * image.width + x]
    }
}
