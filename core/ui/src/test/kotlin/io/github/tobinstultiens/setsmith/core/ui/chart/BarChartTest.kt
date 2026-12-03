package io.github.tobinstultiens.setsmith.core.ui.chart

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BarChartTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val margins = ChartMargins(56f, 22f, 12f, 24f)

    private fun spec(
        vararg series: List<Double>,
        groups: Int = 3,
    ) = BarChartSpec(
        groupLabels = List(groups) { "G$it" },
        series = series.mapIndexed { index, values -> BarSeries("S$index", values) },
        formatY = { "%.0f".format(it) },
        yLabel = "Sets",
    )

    @Test
    fun `a higher value is a higher bar and every bar stands on the axis`() {
        val layout = BarChartLayout.of(spec(listOf(10.0, 20.0, 0.0)), 360f, 240f, margins)
        val low = layout.bar(0, 0, 10.0)
        val high = layout.bar(1, 0, 20.0)
        assertTrue(high.height > low.height)
        assertEquals(2f, high.height / low.height, 0.0001f)
        assertEquals(layout.plot.bottom, low.bottom, 0f)
        assertEquals(0f, layout.bar(2, 0, 0.0).height, 0f)
    }

    @Test
    fun `the bars of a group sit side by side inside the group and groups do not overlap`() {
        val layout = BarChartLayout.of(spec(listOf(1.0, 2.0, 3.0), listOf(3.0, 2.0, 1.0)), 360f, 240f, margins)
        val first = layout.bar(0, 0, 1.0)
        val second = layout.bar(0, 1, 3.0)
        assertEquals(first.right, second.left, 0.001f)
        assertEquals(first.width, second.width, 0.001f)
        val nextGroup = layout.bar(1, 0, 2.0)
        assertTrue(second.right < nextGroup.left)
        assertTrue(first.left >= layout.plot.left && layout.bar(2, 1, 1.0).right <= layout.plot.right)
        assertEquals(layout.plot.left + layout.groupWidth / 2, layout.groupCenter(0), 0.001f)
    }

    @Test
    fun `the axis starts at zero and reaches the highest bar with round ticks`() {
        val layout = BarChartLayout.of(spec(listOf(40.0, 95.0, 10.0)), 360f, 240f, margins)
        assertEquals(0.0, layout.yTicks.first(), 0.0)
        assertTrue(layout.yMax > 95.0)
        assertTrue(layout.yTicks.all { it in 0.0..layout.yMax })
        assertTrue(layout.yPx(95.0) >= layout.plot.top)
    }

    @Test
    fun `all zeros and no series still give a range`() {
        assertEquals(1.0, BarChartLayout.of(spec(listOf(0.0, 0.0, 0.0)), 360f, 240f, margins).yMax, 0.0)
        assertEquals(1.0, BarChartLayout.of(spec(), 360f, 240f, margins).yMax, 0.0)
    }

    @Test
    fun `the chart is described for TalkBack and draws, also with no data`() {
        composeRule.setContent {
            SetsmithTheme {
                BarChart(
                    spec = spec(listOf(1.0, 2.0, 3.0), listOf(3.0, 2.0, 1.0)),
                    contentDescription = "Sets per month",
                    modifier = Modifier.width(360.dp).height(200.dp).testTag("bars"),
                )
                BarChart(
                    spec = spec(groups = 0),
                    contentDescription = "None",
                    modifier = Modifier.width(100.dp).height(100.dp),
                )
            }
        }
        val config = composeRule.onNodeWithTag("bars").fetchSemanticsNode().config
        assertEquals("Sets per month", config[SemanticsProperties.ContentDescription].single())
    }
}
