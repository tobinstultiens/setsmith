package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun RoutineEditorDialogPreview() {
    SetsmithTheme {
        Surface {
            RoutineEditorDialog(
                draft =
                    RoutineDraftUi(
                        isNew = false,
                        name = "Upper / Lower",
                        notes = "Deload every fourth week.",
                        nameError = null,
                        canSave = true,
                    ),
                onNameChange = {},
                onNotesChange = {},
                onSave = {},
                onDismiss = {},
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun DayNameDialogPreview() {
    SetsmithTheme {
        Surface {
            DayNameDialog(
                title = "Add day",
                draft = DayDraftUi(name = "", showError = true),
                onNameChange = {},
                onSave = {},
                onDismiss = {},
            )
        }
    }
}
