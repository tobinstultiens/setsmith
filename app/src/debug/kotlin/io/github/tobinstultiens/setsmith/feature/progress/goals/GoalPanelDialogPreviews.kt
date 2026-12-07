package io.github.tobinstultiens.setsmith.feature.progress.goals

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalState
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun GoalPanelDialogPreview() {
    SetsmithTheme {
        GoalPanelDialog(previewRow(1, GoalType.ESTIMATED_ONE_REP_MAX, 98.19, 110.0, GoalState.IN_PROGRESS), {}, {})
    }
}
