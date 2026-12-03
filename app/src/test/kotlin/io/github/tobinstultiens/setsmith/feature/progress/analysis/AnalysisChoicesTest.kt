package io.github.tobinstultiens.setsmith.feature.progress.analysis

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/** The choices of the analysis are kept in a real `Bundle` the way the system keeps them when the app is killed. */
@RunWith(RobolectricTestRunner::class)
class AnalysisChoicesTest {
    private val today = LocalDate.of(2026, 9, 1)

    private fun afterProcessDeath(handle: SavedStateHandle): SavedStateHandle =
        SavedStateHandle.createHandle(handle.savedStateProvider().saveState(), null)

    @Test
    fun `every choice of every view comes back from a bundle`() {
        val handle = SavedStateHandle()
        handle[AnalysisKeys.VIEW] = AnalysisView.YEARLY.name
        val breakdown =
            BreakdownChoice(
                kind = StatisticsPeriodKind.WEEK,
                anchor = LocalDate.of(2026, 8, 31),
                custom = DateSpan(LocalDate.of(2026, 1, 1), null),
                drill =
                    listOf(
                        PeriodLevel(StatisticsPeriodKind.YEAR, LocalDate.of(2026, 1, 1)),
                        PeriodLevel(StatisticsPeriodKind.MONTH, LocalDate.of(2026, 8, 1)),
                    ),
                categoryId = 2L,
                metric = BreakdownMetric.VOLUME,
            )
        val yearly = YearlyChoice(BreakdownMetric.REPS, listOf(2024, 2026), categoryId = 1L, exerciseId = 3L)
        val duration =
            DurationChoice(GraphRange.CUSTOM, DateSpan(null, LocalDate.of(2026, 9, 30)), selectedX = 20_700.0)
        handle.save(breakdown)
        handle.save(yearly)
        handle.save(duration)

        val restored = afterProcessDeath(handle)

        assertEquals(AnalysisView.YEARLY, restored.view())
        assertEquals(breakdown, restored.restoreBreakdown(today))
        assertEquals(yearly, restored.restoreYearly())
        assertEquals(duration, restored.restoreDuration())
    }

    @Test
    fun `nothing saved gives the month of today, this and last year and all workouts`() {
        val handle = SavedStateHandle()

        assertEquals(AnalysisView.BREAKDOWN, handle.view())
        assertEquals(BreakdownChoice(StatisticsPeriodKind.MONTH, today), handle.restoreBreakdown(today))
        assertEquals(YearlyChoice(), handle.restoreYearly())
        assertEquals(DurationChoice(), handle.restoreDuration())
    }

    @Test
    fun `values that cannot be read fall back to the defaults`() {
        val handle = SavedStateHandle()
        handle[AnalysisKeys.VIEW] = "NOT_A_VIEW"
        handle[AnalysisKeys.KIND] = StatisticsPeriodKind.ALL_TIME.name
        handle[AnalysisKeys.ANCHOR] = "yesterday"
        handle[AnalysisKeys.DRILL] = arrayListOf("MONTH|2026-08-01", "nonsense", "WEEK|bad")
        handle[AnalysisKeys.D_RANGE] = "SOMETIME"

        assertEquals(AnalysisView.BREAKDOWN, handle.view())
        val breakdown = handle.restoreBreakdown(today)
        assertEquals(StatisticsPeriodKind.MONTH, breakdown.kind)
        assertEquals(today, breakdown.anchor)
        assertEquals(listOf(PeriodLevel(StatisticsPeriodKind.MONTH, LocalDate.of(2026, 8, 1))), breakdown.drill)
        assertEquals(GraphRange.ALL, handle.restoreDuration().range)
    }
}
