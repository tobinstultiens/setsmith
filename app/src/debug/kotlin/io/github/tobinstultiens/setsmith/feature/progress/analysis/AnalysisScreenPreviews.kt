package io.github.tobinstultiens.setsmith.feature.progress.analysis

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownFigures
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownShares
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun AnalysisScreenPreview() {
    SetsmithTheme {
        AnalysisScreen(
            state =
                AnalysisUiState(
                    isLoading = false,
                    breakdown =
                        BreakdownUiState(
                            period = StatisticsPeriodKind.MONTH,
                            metric = BreakdownMetric.SETS,
                            total = BreakdownFigures(17, 33, 270, 6563.4783),
                            rows =
                                listOf(
                                    BreakdownRowUi(
                                        id = 1,
                                        name = "Strength",
                                        color = 0xFFD32F2F.toInt(),
                                        figures = BreakdownFigures(13, 24, 110, 6563.4783),
                                        shares = BreakdownShares(76.5, 72.7, 40.7, 100.0),
                                    ),
                                ),
                        ),
                ),
            actions = AnalysisActions.None,
        )
    }
}
