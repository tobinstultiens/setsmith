package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun NotesPanelPreview() {
    SetsmithTheme {
        NotesPanelSheet(
            exerciseName = "Barbell Bench Press",
            notes = "Elbows tucked\nPause on the chest",
            link = "https://example.com",
            canOpenLink = true,
            panel = NotesPanelUi(),
            actions = TrainingNotesActions(),
        )
    }
}

@PreviewLightDark
@Composable
private fun NotesPanelLinkCannotOpenPreview() {
    SetsmithTheme {
        NotesPanelSheet(
            exerciseName = "Barbell Bench Press",
            notes = "",
            link = "file:///sdcard/video.mp4",
            canOpenLink = false,
            panel = NotesPanelUi(),
            actions = TrainingNotesActions(),
        )
    }
}
