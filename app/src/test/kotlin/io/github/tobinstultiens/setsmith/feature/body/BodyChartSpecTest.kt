package io.github.tobinstultiens.setsmith.feature.body

import io.github.tobinstultiens.setsmith.core.domain.calc.GraphPoint
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoalKind
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** What the body graph hands the shared chart: points, options and the goal line (BDY-02). */
class BodyChartSpecTest {
    private val start = LocalDate.of(2026, 10, 1)
    private val points =
        listOf(82.0, 81.6, 81.1).mapIndexed { index, value ->
            val date = start.plusWeeks(index.toLong())
            GraphPoint(date.toEpochDay().toDouble(), value, date)
        }

    private fun spec(
        goal: GoalSummary = GoalSummary(),
        options: GraphOptions = GraphOptions.Default,
    ) = MeasurementGraphUiState(isLoading = false, points = points, goal = goal, options = options).let {
        bodyChartSpec(it, "kg", it.goalLine?.let { value -> "Goal $value" }, { "x" }, { "y" })
    }

    @Test
    fun `a specific-value goal is the labelled reference line`() {
        val spec = spec(goal = GoalSummary(MeasurementGoalKind.SPECIFIC_VALUE, 79.0))

        assertEquals(79.0, spec.referenceY!!, 0.0)
        assertEquals("Goal 79.0", spec.referenceLabel)
    }

    @Test
    fun `no goal, or an increase or decrease goal, draws no reference line`() {
        for (goal in listOf(GoalSummary(), GoalSummary(MeasurementGoalKind.DECREASE))) {
            assertNull(spec(goal = goal).referenceY)
            assertNull(spec(goal = goal).referenceLabel)
        }
    }

    @Test
    fun `the options of the exercise graphs apply`() {
        val plain = spec(options = GraphOptions(showPoints = true, showTrendLine = false, startAtZero = false))
        assertTrue(plain.showPoints)
        assertNull(plain.trend)
        assertFalse(plain.startAtZero)

        val all = spec(options = GraphOptions(showPoints = false, showTrendLine = true, startAtZero = true))
        assertFalse(all.showPoints)
        assertNotNull(all.trend)
        assertTrue(all.startAtZero)
        assertEquals(points.map { it.x }, all.points.map { it.x })
        assertEquals(points.first().x, all.xTicks.first(), 0.0)
        assertEquals(points.last().x, all.xTicks.last(), 0.0)
    }
}
