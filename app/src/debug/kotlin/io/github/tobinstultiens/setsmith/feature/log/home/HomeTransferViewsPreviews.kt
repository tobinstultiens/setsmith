package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDaySnapshot
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMovePlan
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.LocalDate

@PreviewLightDark
@Composable
private fun MoveWorkoutDialogPreview() {
    val day = LocalDate.of(2026, 12, 2)
    SetsmithTheme {
        MoveWorkoutDialog(
            HomeMoveUi(
                WorkoutMovePlan(
                    from = day,
                    to = day.plusDays(2),
                    moved = WorkoutDaySnapshot(listOf(1, 2, 3), 2, "Heavy day"),
                    target = WorkoutDaySnapshot(listOf(4, 5), 1, "Rest after"),
                ),
            ),
            HomeTransferActions(),
        )
    }
}
