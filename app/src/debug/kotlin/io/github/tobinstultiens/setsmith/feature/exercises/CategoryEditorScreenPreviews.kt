package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryContents
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun CategoryEditorScreenPreview() {
    SetsmithTheme {
        CategoryEditorScreen(
            state =
                CategoryEditorUiState(
                    isLoading = false,
                    isNew = false,
                    storedName = "Chest",
                    name = "chest",
                    color = CategoryRules.palette[0],
                    nameError = CategoryNameError.TAKEN,
                ),
            actions = CategoryEditorActions({}, {}, {}, {}, {}, {}, {}),
        )
    }
}

@PreviewLightDark
@Composable
private fun CategoryDeleteConfirmationPreview() {
    SetsmithTheme {
        CategoryEditorScreen(
            state =
                CategoryEditorUiState(
                    isLoading = false,
                    isNew = false,
                    storedName = "Chest",
                    name = "Chest",
                    color = CategoryRules.palette[0],
                    canSave = true,
                    deletion =
                        PendingDeletion(
                            CategoryContents(exerciseCount = 5, setCount = 1),
                            countsChanged = false,
                        ),
                ),
            actions = CategoryEditorActions({}, {}, {}, {}, {}, {}, {}),
        )
    }
}
