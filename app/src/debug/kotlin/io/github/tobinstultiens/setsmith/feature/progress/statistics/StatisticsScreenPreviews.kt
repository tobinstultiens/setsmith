package io.github.tobinstultiens.setsmith.feature.progress.statistics

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseStatistics
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticBest
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.LocalDate

@PreviewLightDark
@Composable
private fun StatisticsTabPreview() {
    val set = WorkoutSet(id = 1, exerciseId = 1, date = LocalDate.of(2026, 11, 2), weightKg = 90.0, reps = 4)
    SetsmithTheme {
        StatisticsTab(
            state =
                StatisticsUiState(
                    isLoading = false,
                    exerciseType = ExerciseType.WEIGHT_AND_REPS,
                    weightSystem = UnitSystem.METRIC,
                    period = StatisticsPeriodKind.MONTH,
                    span = DateSpan(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)),
                    statistics =
                        ExerciseStatistics(
                            workouts = 3,
                            sets = 9,
                            reps = 40,
                            volumeKg = 3200.0,
                            maxWeight = StatisticBest(90.0, set),
                        ),
                ),
            onPeriodChange = {},
            onStartChange = {},
            onEndChange = {},
            onStatisticClick = {},
            onPanelDismiss = {},
            onGoToDay = {},
        )
    }
}
