package io.github.tobinstultiens.setsmith.shared

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun SupersetEditorPreview() {
    val arms = SupersetLabel(1, "Arms", CategoryRules.palette[4], listOf(2, 3))
    SetsmithTheme {
        Surface {
            SupersetEditorDialog(
                editor =
                    SupersetEditorUi(
                        superset = arms,
                        name = "Arms",
                        color = arms.color,
                        jumpBetweenExercises = true,
                        members = listOf(SupersetMemberUi(2, "Barbell Curl"), SupersetMemberUi(3, "Triceps Pushdown")),
                        colors = CategoryRules.palette,
                    ),
                actions = SupersetDialogActions(),
            )
        }
    }
}
