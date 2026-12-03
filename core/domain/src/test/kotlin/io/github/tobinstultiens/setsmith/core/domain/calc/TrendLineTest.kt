package io.github.tobinstultiens.setsmith.core.domain.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class TrendLineTest {
    private val date = LocalDate.of(2026, 1, 1)

    private fun points(vararg xy: Pair<Double, Double>) = xy.map { (x, y) -> GraphPoint(x, y, date) }

    @Test
    fun `two points give the line through them`() {
        val line = TrendLine.of(points(1.0 to 10.0, 3.0 to 20.0))!!
        assertEquals(5.0, line.slope, 1e-12)
        assertEquals(5.0, line.intercept, 1e-12)
        assertEquals(30.0, line.valueAt(5.0), 1e-12)
    }

    @Test
    fun `many points give the least-squares line`() {
        // x 1..5, y 2, 4, 5, 4, 5: mean x 3, mean y 4; sxy = (-2)(-2) + (-1)(0) + 0 + (1)(0) + (2)(1) = 6; sxx = 10.
        val line = TrendLine.of(points(1.0 to 2.0, 2.0 to 4.0, 3.0 to 5.0, 4.0 to 4.0, 5.0 to 5.0))!!
        assertEquals(0.6, line.slope, 1e-12)
        assertEquals(2.2, line.intercept, 1e-12)
    }

    @Test
    fun `points on a straight line are fitted exactly, also at day numbers`() {
        val start = LocalDate.of(2026, 3, 1).toEpochDay().toDouble()
        val pts = (0..9).map { GraphPoint(start + it * 3, 50.0 + 0.5 * it * 3, date) }
        val line = TrendLine.of(pts)!!
        assertEquals(0.5, line.slope, 1e-9)
        assertEquals(50.0, line.valueAt(start), 1e-6)
    }

    @Test
    fun `a flat series has slope zero`() {
        assertEquals(0.0, TrendLine.of(points(1.0 to 7.0, 2.0 to 7.0, 9.0 to 7.0))!!.slope, 0.0)
    }

    @Test
    fun `a single point or none gives no line`() {
        assertNull(TrendLine.of(points(1.0 to 7.0)))
        assertNull(TrendLine.of(emptyList()))
    }

    @Test
    fun `points that are all on one day give no line`() {
        assertNull(TrendLine.of(points(5.0 to 1.0, 5.0 to 2.0, 5.0 to 3.0)))
    }

    @Test
    fun `a series has a trend only from two points`() {
        val one = GraphSeries(GraphMetric.MAX_WEIGHT, GraphUnit.KILOGRAMS, points(1.0 to 1.0))
        val two = GraphSeries(GraphMetric.MAX_WEIGHT, GraphUnit.KILOGRAMS, points(1.0 to 1.0, 2.0 to 3.0))
        assertNull(one.trend)
        assertNotNull(two.trend)
    }
}
