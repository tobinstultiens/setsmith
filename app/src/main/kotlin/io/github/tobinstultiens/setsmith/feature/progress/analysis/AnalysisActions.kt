package io.github.tobinstultiens.setsmith.feature.progress.analysis

import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import java.time.LocalDate

/** Everything the analysis screen can ask for, so that the screen does not hold the ViewModel. */
data class AnalysisActions(
    val onBack: () -> Unit,
    val onUp: () -> Unit,
    val onViewChange: (AnalysisView) -> Unit,
    val onPeriodChange: (StatisticsPeriodKind) -> Unit,
    val onStep: (Int) -> Unit,
    val onStartChange: (LocalDate) -> Unit,
    val onEndChange: (LocalDate) -> Unit,
    val onMetricChange: (BreakdownMetric) -> Unit,
    val onCategoryOpen: (Long) -> Unit,
    val onChildOpen: (ChildPeriodUi) -> Unit,
    val onYearlyMetricChange: (BreakdownMetric) -> Unit,
    val onYearToggle: (Int) -> Unit,
    val onYearlyCategoryChange: (Long?) -> Unit,
    val onYearlyExerciseChange: (Long?) -> Unit,
    val onRangeChange: (GraphRange) -> Unit,
    val onDurationStartChange: (LocalDate) -> Unit,
    val onDurationEndChange: (LocalDate) -> Unit,
    val onPointSelect: (Int?) -> Unit,
) {
    companion object {
        /** Actions that do nothing, for previews. */
        val None =
            AnalysisActions(
                {},
                {},
                {},
                {},
                {},
                {},
                {},
                {},
                {},
                {},
                {},
                {},
                {},
                {},
                {},
                {},
                {},
                {},
            )
    }
}
