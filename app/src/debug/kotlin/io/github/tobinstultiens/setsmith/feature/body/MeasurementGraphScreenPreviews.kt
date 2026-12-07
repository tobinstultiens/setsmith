package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalRemaining
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphPoint
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoalKind
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.LocalDate

@PreviewLightDark
@Composable
private fun MeasurementGraphScreenPreview() {
    val start = LocalDate.of(2026, 10, 1)
    SetsmithTheme {
        MeasurementGraphScreen(
            state =
                MeasurementGraphUiState(
                    isLoading = false,
                    name = "Body Weight",
                    measurements = listOf(GraphMeasurementOption(1, "Body Weight"), GraphMeasurementOption(2, "Waist")),
                    measurementId = 1,
                    unit = ShownUnit(MeasurementUnit.KILOGRAMS),
                    hasEntries = true,
                    points =
                        listOf(82.4, 82.0, 81.7, 81.9, 81.2).mapIndexed { index, value ->
                            val date = start.plusDays(index * 7L)
                            GraphPoint(date.toEpochDay().toDouble(), value, date)
                        },
                    goal = GoalSummary(MeasurementGoalKind.SPECIFIC_VALUE, 79.0),
                    status = GoalStatus(remaining = GoalRemaining.ToGo(2.2, ValueDirection.DOWN)),
                    options = GraphOptions(showTrendLine = true),
                ),
            actions = MeasurementGraphActions(),
        )
    }
}
