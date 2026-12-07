package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun OneLineTopBarPreview() {
    SetsmithTheme {
        Surface {
            Column {
                OneLineTopBar(
                    title = "Setsmith",
                    navigationIcon = { IconButton(onClick = {}) { Icon(SetsmithIcons.Menu, "Open navigation") } },
                    actions = listOf(TopBarAction(SetsmithIcons.Calendar, "Calendar") {}),
                    overflow = { IconButton(onClick = {}) { Icon(SetsmithIcons.MoreVert, "More") } },
                )
                OneLineTopBar(
                    title = "Barbell Bench Press with a very long name that does not fit",
                    navigationIcon = { IconButton(onClick = {}) { Icon(SetsmithIcons.ArrowBack, "Back") } },
                    onTitleClick = {},
                    actions =
                        listOf(
                            TopBarAction(SetsmithIcons.Timer, "Rest timer") {},
                            TopBarAction(SetsmithIcons.Trophy, "Records") {},
                            TopBarAction(SetsmithIcons.Notes, "Notes") {},
                        ),
                    overflow = { IconButton(onClick = {}) { Icon(SetsmithIcons.MoreVert, "Calculators") } },
                )
            }
        }
    }
}
