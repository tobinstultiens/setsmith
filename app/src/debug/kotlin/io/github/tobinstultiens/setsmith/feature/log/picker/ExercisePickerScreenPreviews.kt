package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseUsage
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.LocalDate

@PreviewLightDark
@Composable
private fun ExercisePickerCategoriesPreview() {
    SetsmithTheme {
        ExercisePickerScreen(
            state =
                ExercisePickerUiState(
                    isLoading = false,
                    categories =
                        listOf(
                            PickerCategoryUi(1, "Chest", 0xFFD32F2F.toInt()),
                            PickerCategoryUi(2, "Legs", 0xFF1976D2.toInt()),
                        ),
                    favourites =
                        listOf(PickerExerciseUi(1, "Barbell Squat", "Legs", 0xFF1976D2.toInt(), isFavourite = true)),
                ),
            onBackClick = {},
            onQueryChange = {},
            onCategoryClick = {},
            onExerciseClick = {},
            onEditCategoriesClick = {},
            onNewExerciseClick = {},
            onEditExerciseClick = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun ExercisePickerResultsPreview() {
    SetsmithTheme {
        ExercisePickerScreen(
            state =
                ExercisePickerUiState(
                    mode = PickerMode.SEARCH_RESULTS,
                    query = "pre bar",
                    isLoading = false,
                    showUsage = true,
                    exercises =
                        listOf(
                            PickerExerciseUi(
                                1,
                                "Barbell Bench Press",
                                "Chest",
                                0xFFD32F2F.toInt(),
                                isFavourite = true,
                                usage = ExerciseUsage(12, LocalDate.of(2026, 3, 2)),
                            ),
                            PickerExerciseUi(2, "Barbell Row", "Back", 0xFF1976D2.toInt()),
                        ),
                ),
            onBackClick = {},
            onQueryChange = {},
            onCategoryClick = {},
            onExerciseClick = {},
            onEditCategoriesClick = {},
            onNewExerciseClick = {},
            onEditExerciseClick = {},
        )
    }
}
