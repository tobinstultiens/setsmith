package io.github.tobinstultiens.setsmith.core.ui.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where the label of a reference line goes (issue 92): never on the data, the old place where that is free. */
class ReferenceLabelPlacementTest {
    private val margins = ChartMargins(56f, 22f, 12f, 24f)
    private val labelWidth = 80f
    private val labelHeight = 14f
    private val gap = 4f
    private val clearance = 6f

    private fun spec(
        goal: Double,
        vararg points: Pair<Double, Double>,
    ) = LineChartSpec(
        points = points.map { ChartPoint(it.first, it.second) },
        xTicks = emptyList(),
        formatX = { "" },
        formatY = { "" },
        yLabel = "kg",
        referenceY = goal,
        referenceLabel = "Goal",
    )

    private fun place(
        spec: LineChartSpec,
        width: Float = 360f,
        height: Float = 240f,
    ): Pair<LineChartLayout, Offset> {
        val layout = LineChartLayout.of(spec, width, height, margins)
        return layout to ReferenceLabelPlacement.forChart(spec, layout, labelWidth, labelHeight, gap, clearance)
    }

    private fun assertClear(
        spec: LineChartSpec,
        layout: LineChartLayout,
        at: Offset,
    ) {
        val box = Rect(at.x, at.y, at.x + labelWidth, at.y + labelHeight)
        val segments = ReferenceLabelPlacement.obstacles(spec.points.map { layout.position(it) })
        assertTrue("label $box inside the plot", box.left >= layout.plot.left - 0.01f)
        assertTrue("label $box inside the plot", box.right <= layout.plot.right + 0.01f)
        segments.forEach { assertFalse("label $box touches $it", it.touches(box.inflate(clearance - 1f))) }
        val lineY = layout.yPx(spec.referenceY!!)
        assertFalse("label $box sits on the reference line", lineY > box.top && lineY < box.bottom)
    }

    private val rising = arrayOf(0.0 to 10.0, 10.0 to 30.0, 40.0 to 20.0)

    @Test
    fun `without data near the right end the label is above the line there, as before`() {
        val spec = spec(5.0, *rising)
        val (layout, at) = place(spec)
        assertEquals(layout.plot.right - labelWidth, at.x, 0.01f)
        assertEquals(layout.yPx(5.0) - gap - labelHeight, at.y, 0.01f)
    }

    @Test
    fun `a goal at the top has its label below the line at the right end`() {
        val spec = spec(45.0, *rising)
        val (layout, at) = place(spec)
        assertEquals(layout.plot.right - labelWidth, at.x, 0.01f)
        assertEquals(layout.yPx(45.0) + gap, at.y, 0.01f)
    }

    @Test
    fun `a goal above the data and one below it never get a label on the data`() {
        listOf(60.0, 2.0).forEach { goal ->
            val spec = spec(goal, *rising)
            val (layout, at) = place(spec)
            assertClear(spec, layout, at)
        }
    }

    @Test
    fun `the issue's two entries with the goal between them move the label off the line`() {
        // 82.6 on 1 December, 79.8 on 4 December, goal 80 kg: the line crosses the goal near the right end.
        val spec = spec(80.0, 1.0 to 82.6, 4.0 to 79.8)
        listOf(360f to 240f, 800f to 240f, 360f to 520f).forEach { (w, h) ->
            val (layout, at) = place(spec, w, h)
            assertClear(spec, layout, at)
            assertTrue("moved left of the right end", at.x < layout.plot.right - labelWidth)
        }
    }

    @Test
    fun `a goal inside the range of a zigzag finds room beside the line`() {
        val spec = spec(20.0, 0.0 to 10.0, 10.0 to 30.0, 20.0 to 12.0, 40.0 to 28.0)
        listOf(360f to 240f, 800f to 240f).forEach { (w, h) ->
            val (layout, at) = place(spec, w, h)
            assertClear(spec, layout, at)
        }
    }

    @Test
    fun `a single point is kept clear of too`() {
        val spec = spec(80.0, 5.0 to 80.2)
        val (layout, at) = place(spec)
        val box = Rect(at.x, at.y, at.x + labelWidth, at.y + labelHeight)
        assertFalse(box.inflate(clearance - 1f).contains(layout.position(spec.points.single())))
    }

    @Test
    fun `where the data leaves no room the label goes above the plot, outside the data`() {
        // A dense zigzag across the plot: the label fits between no two strokes.
        val points = (0..60).map { it.toDouble() to if (it % 2 == 0) 10.0 else 30.0 }.toTypedArray()
        val spec = spec(20.0, *points)
        val (layout, at) = place(spec)
        assertEquals(layout.plot.top - gap - labelHeight, at.y, 0.01f)
        assertEquals(layout.plot.right - labelWidth, at.x, 0.01f)
    }

    @Test
    fun `a segment touches a box only where it passes through it`() {
        val box = Rect(10f, 10f, 20f, 20f)
        assertTrue(Segment(Offset(0f, 0f), Offset(30f, 30f)).touches(box))
        assertFalse(Segment(Offset(0f, 0f), Offset(30f, 0f)).touches(box))
        assertTrue(Segment(Offset(15f, 15f), Offset(15f, 15f)).touches(box))
        assertFalse(Segment(Offset(25f, 25f), Offset(25f, 25f)).touches(box))
    }
}
