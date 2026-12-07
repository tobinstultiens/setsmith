package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

private val previewState =
    ExerciseEditorUiState(
        isLoading = false,
        isNew = false,
        storedName = "Barbell Bench Press",
        name = "Barbell Bench Press",
        notes = "Pause on the chest",
        categoryId = 1,
        categories =
            listOf(
                EditorCategoryUi(1, "Chest", 0xFFE53935.toInt()),
                EditorCategoryUi(2, "Legs", 0xFF6D4C41.toInt()),
            ),
        canSave = true,
        loggedSets = 42,
    )

@PreviewLightDark
@Composable
private fun ExerciseEditorScreenPreview() {
    SetsmithTheme { ExerciseEditorScreen(state = previewState, actions = previewActions) }
}

@PreviewLightDark
@Composable
private fun NewExerciseScreenPreview() {
    SetsmithTheme { ExerciseEditorScreen(state = previewState.copy(isNew = true), actions = previewActions) }
}
