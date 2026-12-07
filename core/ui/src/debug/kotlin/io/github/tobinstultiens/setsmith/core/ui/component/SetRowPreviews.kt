package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun SetRowPreview() {
    SetsmithTheme {
        Surface {
            Column {
                SetRow(number = 1, summary = "80 kg x 8", onClick = {}, onCommentClick = {})
                SetRow(
                    number = 2,
                    summary = "82.5 kg x 6",
                    onClick = {},
                    comment = "Felt heavy",
                    isPersonalRecord = true,
                    onCommentClick = {},
                )
                SetRow(number = 3, summary = "82.5 kg x 5", onClick = {}, isSelected = true)
                SetRow(
                    number = 4,
                    summary = "82.5 kg x 5",
                    onClick = {},
                    onCommentClick = {},
                    isCompleted = true,
                    onCompletedChange = {},
                )
            }
        }
    }
}
