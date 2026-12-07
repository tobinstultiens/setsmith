package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseRemoval
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun SelectionTopBarPreview() {
    SetsmithTheme {
        SelectionTopBar(HomeSelectionUi(listOf(1, 2)), HomeSelectionActions())
    }
}

@PreviewLightDark
@Composable
private fun DeleteExercisesDialogPreview() {
    SetsmithTheme {
        DeleteExercisesDialog(HomeDeletionUi(WorkoutExerciseRemoval(2, 5, 1)), HomeSelectionActions())
    }
}
