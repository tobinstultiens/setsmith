package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeMeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.ui.chart.LineChartLayout
import io.github.tobinstultiens.setsmith.core.ui.chart.ReferenceLabelPlacement
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * The body graph with the data of issue 92 (82.6 kg, three days later 79.8 kg, goal 80 kg): the goal's label is placed
 * where it touches neither the data line nor a point, in portrait and in landscape. The test takes the chart as the
 * screen drew it (its size, its spec) and asks the placement the drawing uses.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class BodyGraphGoalLabelTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 4)
    private val repository = FakeMeasurementRepository()
    private val settings = FakeSettingsRepository()
    private val clock = fixedClock("2026-12-04T07:30:00Z")
    private val viewModels = FakeBodyTrackerViewModels(repository, settings, clock)

    private fun checkLabelClearOfData() {
        runBlocking {
            repository.saveEntry(
                MeasurementEntry(measurementId = 1, dateTime = today.minusDays(3).atTime(7, 30), value = 82.6),
            )
            repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = today.atTime(7, 30), value = 79.8))
            repository.setGoal(1, MeasurementGoal.SpecificValue(80.0, start = 82.6))
        }
        composeRule.openBodyTrackerFromHomeMenu(viewModels, settings, clock)
        composeRule.onNodeWithText("Graph").performClick()
        composeRule.waitForIdle()

        val state = viewModels.graph.uiState.value
        val spec = bodyChartSpec(state, "kg", "Goal 80 kg", { it.toString() }, { it.toString() })
        val node = composeRule.onNodeWithTag(BODY_GRAPH_CHART_TAG).fetchSemanticsNode()
        val density = composeRule.density
        val layout = LineChartLayout.forScreen(spec, node.size.width.toFloat(), node.size.height.toFloat(), density)
        val measurer =
            TextMeasurer(
                createFontFamilyResolver(ApplicationProvider.getApplicationContext()),
                density,
                LayoutDirection.Ltr,
            )
        val text = measurer.measure("Goal 80 kg", TextStyle(fontSize = 11.sp), maxLines = 1)
        val gap = with(density) { 4.dp.toPx() }
        val clearance = with(density) { 6.dp.toPx() }
        val at =
            ReferenceLabelPlacement.forChart(
                spec,
                layout,
                text.size.width.toFloat(),
                text.size.height.toFloat(),
                gap,
                clearance,
            )
        assertNotNull(at)
        val box = Rect(at.x, at.y, at.x + text.size.width, at.y + text.size.height)
        val segments = ReferenceLabelPlacement.obstacles(spec.points.map { layout.position(it) })
        segments.forEach { assertFalse("label $box touches the data $it", it.touches(box.inflate(clearance))) }
        val lineY = layout.yPx(80.0)
        assertFalse("label $box sits on the goal line", lineY > box.top && lineY < box.bottom)
    }

    @Test
    fun `in portrait the goal label stays off the data of the issue`() = checkLabelClearOfData()

    @Config(qualifiers = "w800dp-h360dp-land")
    @Test
    fun `in landscape the goal label stays off the data of the issue`() = checkLabelClearOfData()
}
