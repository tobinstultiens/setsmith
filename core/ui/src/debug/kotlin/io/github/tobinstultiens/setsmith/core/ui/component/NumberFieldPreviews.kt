package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

@PreviewLightDark
@Composable
private fun NumberFieldPreview() {
    SetsmithTheme {
        Surface {
            Column(modifier = Modifier.padding(Spacing.Lg)) {
                NumberField(value = 81.5, onValueChange = {}, label = "Value", unit = "kg")
            }
        }
    }
}
