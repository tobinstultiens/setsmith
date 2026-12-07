package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun ManageCategoriesScreenPreview() {
    SetsmithTheme {
        ManageCategoriesScreen(
            state =
                ManageCategoriesUiState(
                    isLoading = false,
                    order = CategoryOrder.MANUAL,
                    categories =
                        listOf(
                            ManagedCategoryRow(1, "Legs", 0xFF6D4C41.toInt()),
                            ManagedCategoryRow(2, "Abs", 0xFFF9A825.toInt()),
                            ManagedCategoryRow(3, "Chest", 0xFFE53935.toInt()),
                        ),
                ),
            actions = ManageCategoriesActions({}, {}, {}, {}, {}, { _, _ -> }),
        )
    }
}
