package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun OptionalTimeEntryPreview() {
    SetsmithTheme {
        Surface {
            OptionalTimeEntry(seconds = null, onSecondsChange = {})
        }
    }
}

@PreviewLightDark
@Composable
private fun TimeEntryPreview() {
    SetsmithTheme {
        Surface {
            TimeEntry(seconds = 3723, onSecondsChange = {})
        }
    }
}
