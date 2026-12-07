package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.component.TopBarAction
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun ExerciseTopBarPreview() {
    SetsmithTheme {
        ExerciseTopBar(
            title = "Barbell Bench Press with a very long name that does not fit",
            onBackClick = {},
            notes = notesBarAction(hasNotesOrLink = true) {},
            progress = ProgressAction(hasRecords = true) {},
            onTitleClick = {},
            restTimer = TopBarAction(SetsmithIcons.Hourglass, "Rest timer, 1:05 left", text = "1:05") {},
            calculators = CalculatorActions({}, {}, {}),
        )
    }
}
