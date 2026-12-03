package io.github.tobinstultiens.setsmith.core.ui.chart

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.v2.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The picture of a chart needs real bitmaps, so Robolectric runs this with native graphics. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class LineChartImageTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val spec =
        LineChartSpec(
            points = listOf(ChartPoint(0.0, 10.0), ChartPoint(10.0, 30.0), ChartPoint(40.0, 20.0)),
            xTicks = listOf(0.0, 20.0, 40.0),
            formatX = { "day ${it.toInt()}" },
            formatY = { "%.0f".format(it) },
            yLabel = "Weight (kg)",
            trend = ChartPoint(0.0, 12.0) to ChartPoint(40.0, 24.0),
        )

    @Test
    fun `the shared image is a white picture with text and the line in the accent colour`() {
        lateinit var image: ImageBitmap
        composeRule.setContent {
            val context = LocalContext.current
            image = LineChartImage.render(context, spec, "Bench press", "Estimated 1RM, 1 Mar to 30 Apr")
        }
        composeRule.waitForIdle()
        val pixels = IntArray(image.width * image.height)
        image.readPixels(pixels)
        assertEquals(0xFFFFFFFF.toInt(), pixels[0])
        assertTrue("the line is drawn in the accent colour", pixels.any { it == 0xFF00695C.toInt() })
        assertTrue("there is text", pixels.count { it != 0xFFFFFFFF.toInt() } > 500)
    }
}
