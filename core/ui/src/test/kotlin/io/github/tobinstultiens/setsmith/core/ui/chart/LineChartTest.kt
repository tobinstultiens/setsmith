package io.github.tobinstultiens.setsmith.core.ui.chart

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LineChartTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val points = listOf(ChartPoint(0.0, 10.0), ChartPoint(10.0, 30.0), ChartPoint(40.0, 20.0))
    private val margins = ChartMargins(56f, 22f, 12f, 24f)

    private fun spec(
        trend: Pair<ChartPoint, ChartPoint>? = null,
        startAtZero: Boolean = false,
        invertY: Boolean = false,
        points: List<ChartPoint> = this.points,
        referenceY: Double? = null,
    ) = LineChartSpec(
        points = points,
        xTicks = listOf(0.0, 20.0, 40.0),
        formatX = { "day ${it.toInt()}" },
        formatY = { "%.0f".format(it) },
        yLabel = "Weight (kg)",
        trend = trend,
        startAtZero = startAtZero,
        invertY = invertY,
        referenceY = referenceY,
    )

    @Test
    fun `tapping a point selects it, tapping the background selects nothing and the point stays until then`() {
        var selected by mutableStateOf<Int?>(null)
        composeRule.setContent {
            SetsmithTheme {
                Box(Modifier.width(360.dp).height(240.dp)) {
                    LineChart(
                        spec = spec(),
                        selectedIndex = selected,
                        onSelect = { selected = it },
                        contentDescription = "Chart",
                        pointDescription = { "Point $it" },
                        modifier = Modifier.width(360.dp).height(240.dp).testTag("chart"),
                    )
                }
            }
        }
        val size = composeRule.onNodeWithTag("chart").fetchSemanticsNode().size
        val layout =
            LineChartLayout.of(
                spec(),
                size.width.toFloat(),
                size.height.toFloat(),
                ChartDimensions.margins(composeRule.density),
            )

        composeRule.onNodeWithTag("chart").performTouchInput { click(layout.position(points[1])) }
        assertEquals(1, selected)
        // A tap a few pixels beside the point still finds it; the same point stays selected when tapped again.
        composeRule.onNodeWithTag("chart").performTouchInput { click(layout.position(points[1]) + Offset(10f, 10f)) }
        assertEquals(1, selected)
        composeRule.onNodeWithTag("chart").performTouchInput { click(layout.position(points[2])) }
        assertEquals(2, selected)
        // The background, far from every point.
        composeRule
            .onNodeWithTag(
                "chart",
            ).performTouchInput { click(Offset(layout.plot.right - 4f, layout.plot.top + 4f)) }
        assertNull(selected)
    }

    @Test
    fun `every point can be selected from TalkBack and the chart is described`() {
        var selected by mutableStateOf<Int?>(null)
        composeRule.setContent {
            SetsmithTheme {
                LineChart(
                    spec = spec(),
                    selectedIndex = selected,
                    onSelect = { selected = it },
                    contentDescription = "Chart of the weight",
                    pointDescription = { "Point $it" },
                    modifier = Modifier.width(360.dp).height(240.dp).testTag("chart"),
                )
            }
        }
        val config = composeRule.onNodeWithTag("chart").fetchSemanticsNode().config
        assertEquals("Chart of the weight", config[SemanticsProperties.ContentDescription].single())
        val actions = config[SemanticsActions.CustomActions]
        assertEquals(listOf("Point 0", "Point 1", "Point 2"), actions.map { it.label })
        composeRule.runOnUiThread { actions[2].action() }
        composeRule.waitForIdle()
        assertEquals(2, selected)
    }

    @Test
    fun `a chart with no points and a chart with one point draw without failing`() {
        composeRule.setContent {
            SetsmithTheme {
                LineChart(spec(points = emptyList()), null, {}, "Empty", { "" }, Modifier.width(300.dp).height(200.dp))
                LineChart(spec(points = points.take(1)), 0, {}, "One", { "" }, Modifier.width(300.dp).height(200.dp))
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `the layout puts a larger y higher, a lower pace higher, and x in proportion to its value`() {
        val up = LineChartLayout.of(spec(), 360f, 240f, margins)
        assertTrue(up.yPx(30.0) < up.yPx(10.0))
        val inverted = LineChartLayout.of(spec(invertY = true), 360f, 240f, margins)
        assertTrue(inverted.yPx(30.0) > inverted.yPx(10.0))
        // x 0, 10 and 40: the gap from 10 to 40 is three times the gap from 0 to 10.
        val gap1 = up.xPx(10.0) - up.xPx(0.0)
        val gap2 = up.xPx(40.0) - up.xPx(10.0)
        assertEquals(3f, gap2 / gap1, 0.0001f)
    }

    @Test
    fun `the axis starts at zero when asked and otherwise at the lowest value with a margin`() {
        val zero = LineChartLayout.of(spec(startAtZero = true), 360f, 240f, margins)
        assertEquals(0.0, zero.yMin, 0.0)
        assertEquals(0.0, zero.yTicks.first(), 0.0)
        val free = LineChartLayout.of(spec(), 360f, 240f, margins)
        assertTrue(free.yMin < 10.0 && free.yMin > 0.0)
        assertTrue(free.yMax > 30.0)
        assertTrue(free.yTicks.all { it >= free.yMin && it <= free.yMax })
    }

    @Test
    fun `a single value gets a range around it and nearest finds nothing far away`() {
        val one = listOf(ChartPoint(5.0, 50.0))
        val layout = LineChartLayout.of(spec(points = one), 360f, 240f, margins)
        assertTrue(layout.yMin < 50.0 && layout.yMax > 50.0)
        assertTrue(layout.xMin < 5.0 && layout.xMax > 5.0)
        assertEquals(0, layout.nearest(one, layout.position(one[0]), 10f))
        assertNull(layout.nearest(one, layout.position(one[0]) + Offset(100f, 0f), 10f))
    }

    @Test
    fun `a reference line is always in the range and charts without one are unchanged`() {
        val plain = LineChartLayout.of(spec(), 360f, 240f, margins)
        val average = LineChartLayout.of(spec(referenceY = 20.0), 360f, 240f, margins)
        assertEquals(plain.yMin, average.yMin, 0.0)
        assertEquals(plain.yMax, average.yMax, 0.0)
        assertEquals(plain.yTicks, average.yTicks)
        val high = LineChartLayout.of(spec(referenceY = 100.0), 360f, 240f, margins)
        assertTrue(high.yMax >= 100.0)
        assertTrue(high.yPx(100.0) >= high.plot.top)
    }

    @Test
    fun `a chart with a reference line draws without failing`() {
        composeRule.setContent {
            SetsmithTheme {
                LineChart(
                    spec(referenceY = 20.0),
                    null,
                    {},
                    "With average",
                    { "" },
                    Modifier.width(300.dp).height(200.dp),
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `a labelled reference line outside the values extends the range and draws at either edge`() {
        val labelled = { y: Double ->
            LineChartSpec(
                points = points,
                xTicks = listOf(0.0, 40.0),
                formatX = { "" },
                formatY = { "%.0f".format(it) },
                yLabel = "kg",
                referenceY = y,
                referenceLabel = "Goal $y kg",
            )
        }
        // The label changes nothing in the geometry: the same layout as the line alone.
        val unlabelled = LineChartLayout.of(spec(referenceY = 5.0), 360f, 240f, margins)
        val below = LineChartLayout.of(labelled(5.0), 360f, 240f, margins)
        assertEquals(unlabelled.yMin, below.yMin, 0.0)
        assertEquals(unlabelled.yMax, below.yMax, 0.0)
        assertTrue(below.yMin <= 5.0)
        assertTrue(LineChartLayout.of(labelled(45.0), 360f, 240f, margins).yMax >= 45.0)
        // A goal at the top of the range has its label below the line, one at the bottom above it.
        var goal by mutableStateOf(5.0)
        composeRule.setContent {
            SetsmithTheme {
                LineChart(labelled(goal), null, {}, "With goal", { "" }, Modifier.width(300.dp).height(200.dp))
            }
        }
        composeRule.waitForIdle()
        goal = 45.0
        composeRule.waitForIdle()
    }

    @Test
    fun `nice ticks are round numbers inside the range`() {
        assertEquals(listOf(0.0, 25.0, 50.0, 75.0, 100.0), LineChartLayout.niceTicks(0.0, 100.0, 4))
        assertEquals(listOf(60.0, 70.0, 80.0, 90.0), LineChartLayout.niceTicks(55.0, 95.0, 4))
    }

    @Test
    fun `equal values and negative ranges still get a range and round ticks`() {
        val flat = listOf(ChartPoint(0.0, 50.0), ChartPoint(5.0, 50.0), ChartPoint(9.0, 50.0))
        val layout = LineChartLayout.of(spec(points = flat), 360f, 240f, margins)
        assertTrue(layout.yMin < 50.0 && layout.yMax > 50.0)
        assertTrue(layout.yTicks.isNotEmpty() && layout.yTicks.all { it in layout.yMin..layout.yMax })
        assertEquals(listOf(-10.0, -5.0, 0.0, 5.0, 10.0), LineChartLayout.niceTicks(-10.0, 10.0, 4))
        assertEquals(listOf(5.0), LineChartLayout.niceTicks(5.0, 5.0, 4))
        val only = listOf(ChartPoint(1.0, 0.0))
        val zero = LineChartLayout.of(spec(points = only, startAtZero = true), 360f, 240f, margins)
        assertTrue(zero.yMax > zero.yMin)
    }

    @Test
    fun `an inverted pace axis draws a falling trend upwards and the range holds the trend`() {
        val pace = listOf(ChartPoint(0.0, 360.0), ChartPoint(10.0, 330.0), ChartPoint(20.0, 300.0))
        val trend = ChartPoint(0.0, 360.0) to ChartPoint(20.0, 300.0)
        val layout = LineChartLayout.of(spec(points = pace, trend = trend, invertY = true), 360f, 240f, margins)
        assertTrue(layout.yPx(300.0) < layout.yPx(360.0))
        assertTrue(layout.position(trend.second).y < layout.position(trend.first).y)
        assertTrue(layout.yTicks.all { it in layout.yMin..layout.yMax })
        val wide = ChartPoint(0.0, 400.0) to ChartPoint(20.0, 250.0)
        val withWide = LineChartLayout.of(spec(points = pace, trend = wide, invertY = true), 360f, 240f, margins)
        assertTrue(withWide.yMin <= 250.0 && withWide.yMax >= 400.0)
    }

    @Test
    fun `tick labels come from the formatters and a tap beyond the radius selects nothing`() {
        val s = spec()
        assertEquals(listOf("day 0", "day 20", "day 40"), s.xTicks.map(s.formatX))
        val layout = LineChartLayout.of(s, 360f, 240f, margins)
        assertEquals(layout.yTicks.map { "%.0f".format(it) }, layout.yTicks.map(s.formatY))
        val at = layout.position(points[1])
        assertEquals(1, layout.nearest(points, at + Offset(20f, 0f), 24f))
        assertNull(layout.nearest(points, at + Offset(30f, 0f), 24f))
    }

    @Test
    fun `the chart draws in the light and in the dark theme with each theme's colours`() {
        val seen = mutableListOf<LineChartColors>()
        var mode by mutableStateOf(ThemeMode.LIGHT)
        composeRule.setContent {
            SetsmithTheme(mode) {
                seen += LineChartColors.current()
                LineChart(
                    spec(trend = points.first() to points.last()),
                    1,
                    {},
                    "Chart",
                    { "" },
                    Modifier.width(300.dp).height(200.dp),
                )
            }
        }
        composeRule.waitForIdle()
        mode = ThemeMode.DARK
        composeRule.waitForIdle()
        assertEquals(0xFF00695C.toInt(), seen.first().line.toArgb())
        assertEquals(0xFF4DB6AC.toInt(), seen.last().line.toArgb())
        assertTrue(seen.first().background != seen.last().background)
    }

    @Test
    fun `at most 10 points are offered as accessibility actions, the newest ones`() {
        assertEquals(0 until 5, accessiblePointIndices(5))
        assertEquals(0 until 10, accessiblePointIndices(10))
        assertEquals(213 until 223, accessiblePointIndices(223))
        assertTrue(accessiblePointIndices(0).isEmpty())
    }
}
