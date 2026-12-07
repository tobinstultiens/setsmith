package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun NewCategoryDialogPreview() {
    SetsmithTheme {
        Surface {
            NewCategoryDialog(
                state =
                    NewCategoryUi(
                        name = "chest",
                        color = CategoryRules.palette[1],
                        nameError = CategoryNameError.TAKEN,
                    ),
                actions = NewCategoryActions(),
            )
        }
    }
}
