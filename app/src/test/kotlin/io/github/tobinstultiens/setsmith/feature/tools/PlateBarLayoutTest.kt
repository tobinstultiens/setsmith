package io.github.tobinstultiens.setsmith.feature.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The geometry of the drawn bar (TLS-03): plates grow with their weight, sit in order and always fit. */
class PlateBarLayoutTest {
    private val width = 400f
    private val height = 100f

    private fun layout(weights: List<Double>) =
        PlateBarLayout.layout(weights, heaviest = 50.0, width = width, height = height, thickness = 16f, gap = 1f)

    @Test
    fun `a heavier plate is taller and thicker, the heaviest full height, the lightest still visible`() {
        val plates = layout(listOf(50.0, 25.0, 1.25)).plates

        assertEquals(height, plates[0].height, 0.001f)
        assertTrue(plates[0].height > plates[1].height && plates[1].height > plates[2].height)
        assertTrue(plates[0].width > plates[1].width && plates[1].width > plates[2].width)
        assertTrue(plates[2].height >= height * PlateBarLayout.MIN_FRACTION)
        // Each plate is centred on the bar.
        plates.forEach { assertEquals(height / 2f, it.top + it.height / 2f, 0.001f) }
    }

    @Test
    fun `plates go from the collar outwards without overlapping`() {
        val geometry = layout(listOf(25.0, 20.0, 5.0))

        assertTrue(geometry.plates.first().left > geometry.collar.left + geometry.collar.width)
        geometry.plates.zipWithNext { inner, outer -> assertTrue(outer.left >= inner.left + inner.width) }
    }

    @Test
    fun `many plates are made thinner so they fit on the sleeve`() {
        val geometry = layout(List(40) { 50.0 })

        val last = geometry.plates.last()
        assertTrue(last.left + last.width <= width)
        assertEquals(40, geometry.plates.size)
    }

    @Test
    fun `an empty bar has the shaft and the collar only`() {
        val geometry = layout(emptyList())

        assertEquals(0, geometry.plates.size)
        assertEquals(width, geometry.shaft.width, 0f)
    }
}
