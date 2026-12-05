package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.R
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

/** One entry of the overflow menu of a [FormTopBar] ("Delete", "Save and new"); [destructive] colours it as an error. */
data class FormMenuItem(
    val label: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
)

/**
 * The top bar of every form editor: back at the start, the [title], Save as the check icon at the right (named
 * "Save" for TalkBack, dimmed while [saveEnabled] is false) and, when there are [menu] items, the overflow menu after
 * it ("Delete" of an existing item, "Save and new"). A form has no Save button at its bottom.
 */
@Composable
fun FormTopBar(
    title: String,
    onBack: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    saveEnabled: Boolean = true,
    menu: List<FormMenuItem> = emptyList(),
) {
    OneLineTopBar(
        title = title,
        modifier = modifier,
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.form_back))
            }
        },
        actions =
            listOf(
                TopBarAction(
                    icon = SetsmithIcons.Check,
                    description = stringResource(R.string.form_save),
                    enabled = saveEnabled,
                    onClick = onSave,
                ),
            ),
        overflow = if (menu.isEmpty()) null else ({ FormMenu(menu) }),
    )
}

@Composable
private fun FormMenu(items: List<FormMenuItem>) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(SetsmithIcons.MoreVert, contentDescription = stringResource(R.string.form_more))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for (item in items) {
                DropdownMenuItem(
                    text = {
                        Text(
                            item.label,
                            color = if (item.destructive) MaterialTheme.colorScheme.error else Color.Unspecified,
                        )
                    },
                    enabled = item.enabled,
                    onClick = {
                        expanded = false
                        item.onClick()
                    },
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun FormTopBarPreview() {
    SetsmithTheme {
        FormTopBar(
            title = "Edit exercise",
            onBack = {},
            onSave = {},
            menu = listOf(FormMenuItem("Delete", {}, destructive = true)),
        )
    }
}
