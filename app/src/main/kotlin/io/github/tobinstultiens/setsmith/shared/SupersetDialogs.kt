package io.github.tobinstultiens.setsmith.shared

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetRules
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/*
 * The superset dialogs shared by the home screen (LOG-11) and a routine day (RTN-03): the one that names and colours a
 * new superset, and the editor of one superset. Both look and behave the same in either place.
 */

/** The test tag of the name field of the superset dialogs. */
const val SUPERSET_NAME_FIELD_TAG = "superset-name-field"

/**
 * The dialog that groups the selected exercises. [name] is what was typed, or null while the user has not changed the
 * offered name: the screen then shows the default name, the lowest "Superset N" none of [usedNames] (the day's
 * supersets) has (`SupersetRules.defaultName`). [color] is the chosen colour of [colors] (the category palette).
 */
data class SupersetCreateUi(
    val name: String?,
    val usedNames: List<String>,
    val color: Int,
    val colors: List<Int>,
)

/**
 * The editor of [superset]: its [name], [color], [jumpBetweenExercises] and [restAfterFullRound] (TLS-01) as edited
 * (stored by "Save"), and its members by name (each can be removed at once). A routine day's superset (RTN-03) has no
 * jump option of its own; its editor does not show [jumpBetweenExercises].
 */
data class SupersetEditorUi(
    val superset: SupersetLabel,
    val name: String,
    val color: Int,
    val jumpBetweenExercises: Boolean,
    val members: List<SupersetMemberUi>,
    val colors: List<Int>,
    val restAfterFullRound: Boolean = false,
) {
    val canSave: Boolean get() = name.isNotBlank()

    /** What "Save" stores. */
    val settings: SupersetSettings get() = SupersetSettings(name, color, jumpBetweenExercises, restAfterFullRound)
}

/**
 * A member of a superset in the editor: its [id] (the exercise on the home screen, the routine exercise in a routine
 * day) and its name.
 */
data class SupersetMemberUi(
    val id: Long,
    val name: String,
)

/** What the superset dialogs do; each goes to the screen's ViewModel. */
data class SupersetDialogActions(
    val onCreateNameChange: (String) -> Unit = {},
    val onCreateColorChange: (Int) -> Unit = {},
    val onCreateConfirm: (name: String) -> Unit = {},
    val onCreateDismiss: () -> Unit = {},
    val onEditorNameChange: (String) -> Unit = {},
    val onEditorColorChange: (Int) -> Unit = {},
    val onEditorJumpChange: (Boolean) -> Unit = {},
    val onEditorRestAfterRoundChange: (Boolean) -> Unit = {},
    val onEditorSave: (SupersetSettings) -> Unit = {},
    val onEditorRemove: (memberId: Long) -> Unit = {},
    val onEditorDissolve: () -> Unit = {},
    val onEditorDismiss: () -> Unit = {},
)

/**
 * The name field of the superset dialogs, starting with [initial]; every change goes to [onChange] (kept by the
 * ViewModel, so it survives rotation and the process being killed).
 */
@Composable
private fun SupersetNameField(
    initial: String,
    onChange: (String) -> Unit,
    isError: Boolean,
) {
    val field = rememberTextFieldState(initial)
    val currentOnChange by rememberUpdatedState(onChange)
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect { currentOnChange(it) }
    }
    TextField(
        state = field,
        label = { Text(stringResource(R.string.superset_name_label)) },
        isError = isError,
        supportingText = if (isError) ({ Text(stringResource(R.string.superset_name_required)) }) else null,
        lineLimits = TextFieldLineLimits.SingleLine,
        modifier = Modifier.fillMaxWidth().testTag(SUPERSET_NAME_FIELD_TAG),
    )
}

/**
 * "Superset": the name, offered as the lowest "Superset N" not used on the day ([SupersetRules.defaultName]), and a
 * colour of the palette.
 */
@Composable
fun SupersetCreateDialog(
    dialog: SupersetCreateUi,
    actions: SupersetDialogActions,
) {
    val name = dialog.name ?: defaultNameFor(dialog.usedNames)
    AlertDialog(
        onDismissRequest = actions.onCreateDismiss,
        title = { Text(stringResource(R.string.superset_create_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                SupersetNameField(name, actions.onCreateNameChange, isError = name.isBlank())
                Text(stringResource(R.string.superset_color_label), style = MaterialTheme.typography.labelLarge)
                ColorChoices(dialog.colors, dialog.color, actions.onCreateColorChange)
            }
        },
        confirmButton = {
            TextButton(onClick = { actions.onCreateConfirm(name) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.superset_create_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = actions.onCreateDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

/** The default name of a new superset on a day whose supersets are called [usedNames]: "Superset 1", "Superset 2"… */
@Composable
private fun defaultNameFor(usedNames: List<String>): String {
    val resources = LocalResources.current
    return SupersetRules.defaultName(usedNames) { resources.getString(R.string.superset_default_name, it) }
}

/**
 * The editor of a superset: rename, recolour, "Jump between exercises" (unless [showJump] is false, as in a routine
 * day), "Rest after a full round" (TLS-01), remove a member (it stays, right after the superset, as [removeNote] says)
 * and dissolve. Name, colour and the options are stored by "Save"; removing and dissolving at once.
 */
@Composable
fun SupersetEditorDialog(
    editor: SupersetEditorUi,
    actions: SupersetDialogActions,
    showJump: Boolean = true,
    @StringRes removeNote: Int = R.string.superset_remove_note,
) {
    AlertDialog(
        onDismissRequest = actions.onEditorDismiss,
        title = { Text(stringResource(R.string.superset_editor_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                SupersetNameField(editor.name, actions.onEditorNameChange, isError = !editor.canSave)
                Text(stringResource(R.string.superset_color_label), style = MaterialTheme.typography.labelLarge)
                ColorChoices(editor.colors, editor.color, actions.onEditorColorChange)
                if (showJump) {
                    OptionSwitch(
                        label = R.string.superset_jump_label,
                        description = R.string.superset_jump_description,
                        checked = editor.jumpBetweenExercises,
                        onChange = actions.onEditorJumpChange,
                    )
                }
                OptionSwitch(
                    label = R.string.superset_rest_after_round,
                    description = R.string.superset_rest_after_round_description,
                    checked = editor.restAfterFullRound,
                    onChange = actions.onEditorRestAfterRoundChange,
                )
                Text(stringResource(R.string.superset_members_title), style = MaterialTheme.typography.labelLarge)
                for (member in editor.members) MemberRow(member, editor.color, actions.onEditorRemove)
                Text(
                    text = stringResource(removeNote),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = actions.onEditorDissolve,
                    modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
                ) {
                    Text(stringResource(R.string.superset_dissolve))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { actions.onEditorSave(editor.settings) },
                enabled = editor.canSave,
            ) {
                Text(stringResource(R.string.superset_save))
            }
        },
        dismissButton = {
            TextButton(onClick = actions.onEditorDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun OptionSwitch(
    @StringRes label: Int,
    @StringRes description: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.MinTouchTarget)
                .clickable(role = Role.Switch) { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // The row is the control; the switch only shows its state.
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun MemberRow(
    member: SupersetMemberUi,
    color: Int,
    onRemove: (Long) -> Unit,
) {
    val description = stringResource(R.string.superset_remove_member_description, member.name)
    Row(
        modifier = Modifier.fillMaxWidth().supersetBar(color),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = member.name,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f).padding(start = Spacing.Md),
        )
        TextButton(
            onClick = { onRemove(member.id) },
            modifier = Modifier.heightIn(min = Spacing.MinTouchTarget).semantics { contentDescription = description },
        ) {
            Text(stringResource(R.string.superset_remove_member))
        }
    }
}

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
