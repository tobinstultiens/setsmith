package io.github.tobinstultiens.setsmith.feature.progress.records

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.ActualRecord
import io.github.tobinstultiens.setsmith.core.domain.calc.EstimatedRecord
import io.github.tobinstultiens.setsmith.core.domain.calc.EstimatedRecords
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.LocalDate

@PreviewLightDark
@Composable
private fun RecordsTabPreview() {
    val date = LocalDate.of(2026, 11, 2)
    val set = WorkoutSet(id = 1, exerciseId = 1, date = date, weightKg = 90.0, reps = 4)
    SetsmithTheme {
        RecordsTab(
            state =
                RecordsUiState(
                    isLoading = false,
                    unitSystem = UnitSystem.METRIC,
                    actual = listOf(ActualRecord(4, set, isFaded = false), ActualRecord(3, set.copy(reps = 3), true)),
                    estimated = EstimatedRecords(98.19, set, listOf(EstimatedRecord(1, 98.19))),
                ),
            rangeOpen = false,
            onRangeDismiss = {},
            onStartChange = {},
            onEndChange = {},
            onRecordClick = {},
        )
    }
}
