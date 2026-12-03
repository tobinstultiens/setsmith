package io.github.tobinstultiens.setsmith.feature.log.home

import android.content.res.Resources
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalConfiguration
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
import io.github.tobinstultiens.setsmith.shared.ColorChoices
import io.github.tobinstultiens.setsmith.shared.SupersetLabel
import io.github.tobinstultiens.setsmith.shared.supersetBar

/** The test tag of the name field of the superset dialogs. */
const val SUPERSET_NAME_FIELD_TAG = "superset-name-field"

/** The test tag of an entry of "Copy superset". */
fun copySupersetEntryTag(supersetId: Long) = "copy-superset-$supersetId"

/** What the superset dialogs of the home screen do (LOG-11); each goes to the ViewModel. */
data class HomeSupersetActions(
    val onCreateNameChange: (String) -> Unit = {},
    val onCreateColorChange: (Int) -> Unit = {},
    val onCreateConfirm: (name: String) -> Unit = {},
    val onCreateDismiss: () -> Unit = {},
    val onEdit: (supersetId: Long) -> Unit = {},
    val onEditorNameChange: (String) -> Unit = {},
    val onEditorColorChange: (Int) -> Unit = {},
    val onEditorJumpChange: (Boolean) -> Unit = {},
    val onEditorSave: (SupersetSettings) -> Unit = {},
    val onEditorRemove: (exerciseId: Long) -> Unit = {},
    val onEditorDissolve: () -> Unit = {},
    val onEditorDismiss: () -> Unit = {},
    val onCopyClick: () -> Unit = {},
    val onCopyPick: (CopySupersetEntryUi) -> Unit = {},
    val onCopyDismiss: () -> Unit = {},
    val onMessageShown: () -> Unit = {},
)

/** The open superset dialogs, if any. */
@Composable
internal fun SupersetDialogs(
    state: HomeSupersetUi,
    actions: HomeSupersetActions,
) {
    state.create?.let { SupersetCreateDialog(it, actions) }
    state.editor?.let { SupersetEditorDialog(it, actions) }
    state.copyList?.let { CopySupersetDialog(it, actions) }
}

/** Shows the superset [message] once in [snackbar], then tells [onShown]. */
@Composable
internal fun SupersetMessages(
    snackbar: SnackbarHostState,
    message: SupersetMessage?,
    onShown: () -> Unit,
) {
    val resources = LocalResources.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(supersetMessageText(message, resources))
            currentOnShown()
        }
    }
}

/** The text of [message]. */
internal fun supersetMessageText(
    message: SupersetMessage,
    resources: Resources,
): String =
    when (message) {
        is SupersetMessage.Copied ->
            resources.getQuantityString(R.plurals.copy_superset_done, message.setCount, message.setCount)
        SupersetMessage.CopyChanged -> resources.getString(R.string.copy_superset_changed)
        SupersetMessage.NothingToCopy -> resources.getString(R.string.copy_superset_nothing)
        SupersetMessage.Refused -> resources.getString(R.string.superset_refused)
    }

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
internal fun SupersetCreateDialog(
    dialog: SupersetCreateUi,
    actions: HomeSupersetActions,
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
 * The editor of a superset: rename, recolour, "Jump between exercises", remove a member (it stays in the workout,
 * right after the superset) and dissolve. Name, colour and the option are stored by "Save"; removing and dissolving
 * at once.
 */
@Composable
internal fun SupersetEditorDialog(
    editor: SupersetEditorUi,
    actions: HomeSupersetActions,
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
                JumpSwitch(editor.jumpBetweenExercises, actions.onEditorJumpChange)
                Text(stringResource(R.string.superset_members_title), style = MaterialTheme.typography.labelLarge)
                for (member in editor.members) MemberRow(member, editor.color, actions.onEditorRemove)
                Text(
                    text = stringResource(R.string.superset_remove_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = actions.onEditorDissolve, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
                    Text(stringResource(R.string.superset_dissolve))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    actions.onEditorSave(SupersetSettings(editor.name, editor.color, editor.jumpBetweenExercises))
                },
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
private fun JumpSwitch(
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
            Text(stringResource(R.string.superset_jump_label), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(R.string.superset_jump_description),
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
            onClick = { onRemove(member.exerciseId) },
            modifier = Modifier.heightIn(min = Spacing.MinTouchTarget).semantics { contentDescription = description },
        ) {
            Text(stringResource(R.string.superset_remove_member))
        }
    }
}

/**
 * "Copy superset": the supersets of the latest workouts before the selected day, newest first, each with its name,
 * date and exercises. Choosing one copies it to the selected day.
 */
@Composable
internal fun CopySupersetDialog(
    list: CopySupersetListUi,
    actions: HomeSupersetActions,
) {
    val locale = LocalConfiguration.current.locales[0]
    AlertDialog(
        onDismissRequest = actions.onCopyDismiss,
        title = { Text(stringResource(R.string.copy_superset_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (list.entries.isEmpty()) {
                    Text(stringResource(R.string.copy_superset_empty))
                } else {
                    Text(
                        text = stringResource(R.string.copy_superset_message),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = Spacing.Sm),
                    )
                }
                for (entry in list.entries) {
                    val superset = entry.superset
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag(copySupersetEntryTag(superset.id))
                                .clickable(role = Role.Button) { actions.onCopyPick(entry) }
                                .heightIn(min = Spacing.MinTouchTarget)
                                .supersetBar(superset.color)
                                .padding(start = Spacing.Md, top = Spacing.Sm, bottom = Spacing.Sm),
                    ) {
                        Text(superset.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = transferDate(superset.date, locale),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(entry.exerciseNames.joinToString(", "), style = MaterialTheme.typography.bodyMedium)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = actions.onCopyDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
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
                actions = HomeSupersetActions(),
            )
        }
    }
}
