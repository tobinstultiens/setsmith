package io.github.tobinstultiens.setsmith.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.DropStepEditing
import io.github.tobinstultiens.setsmith.core.domain.model.DropSteps
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** Test tag of one step's row in the "Drop steps" dialog, by its place in the list. */
internal fun dropStepTag(index: Int) = "drop_step_$index"

/**
 * "Drop steps" (EFF-03, the row of the mock-up `docs/design/effort-drop-sets/Settings.dc.html`): the title with what
 * the steps are for under it, and the steps the Drop pop-up offers ("70 · 50 · 30%") at the end; TalkBack reads it as
 * one button with the steps as its state. A tap opens a small dialog that changes them, like the other number
 * settings. Only OK reports the steps, and every list the dialog can reach is one [DropSteps.of] accepts
 * ([DropStepEditing]), so the stored steps are always valid.
 */
@Composable
internal fun DropStepsRow(
    steps: DropSteps,
    onChange: (List<Int>) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.settings_drop_steps)
    val shown = stringResource(R.string.settings_drop_steps_value, steps.percents.joinToString(" · "))
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { open = true }
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Md)
                .semantics(mergeDescendants = true) { stateDescription = shown },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        RowText(
            title = title,
            summary = stringResource(R.string.settings_drop_steps_summary),
            enabled = true,
            modifier = Modifier.weight(1f),
        )
        Text(text = shown, style = MaterialTheme.typography.titleSmall)
    }
    RowDivider()
    if (open) {
        DropStepsDialog(
            initial = steps.percents,
            onConfirm = {
                open = false
                onChange(it)
            },
            onDismiss = { open = false },
        )
    }
}

/**
 * The dialog of [DropStepsRow]: one line of explanation, then one row per step, largest first: the percentage, minus
 * and plus (5 at a time, never past the steps beside it or out of 5 to 95) and Remove (not for the only step). "Add
 * step" under them adds the next smaller free step, up to five. Cancel and OK; the changed steps survive rotation.
 */
@Composable
private fun DropStepsDialog(
    initial: List<Int>,
    onConfirm: (List<Int>) -> Unit,
    onDismiss: () -> Unit,
) {
    var percents by rememberSaveable { mutableStateOf(initial.toIntArray()) }
    val list = percents.toList()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_drop_steps)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.settings_drop_steps_explanation),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = Spacing.Sm),
                )
                list.forEachIndexed { index, percent ->
                    DropStepLine(
                        percent = percent,
                        modifier = Modifier.testTag(dropStepTag(index)),
                        lower = DropStepEditing.stepped(list, index, -1),
                        raise = DropStepEditing.stepped(list, index, 1),
                        remove = DropStepEditing.removed(list, index),
                        onChange = { percents = it.toIntArray() },
                    )
                }
                val added = DropStepEditing.added(list)
                TextButton(
                    onClick = { added?.let { percents = it.toIntArray() } },
                    enabled = added != null,
                    modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
                ) {
                    Text(stringResource(R.string.settings_drop_steps_add))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(list) }) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/**
 * One step of the dialog: "70%", minus, plus and Remove. A button is disabled when its change is not allowed ([lower],
 * [raise] or [remove] is null); otherwise it hands the changed list to [onChange].
 */
@Composable
private fun DropStepLine(
    percent: Int,
    lower: List<Int>?,
    raise: List<Int>?,
    remove: List<Int>?,
    onChange: (List<Int>) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.settings_drop_step_value, percent),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = { lower?.let(onChange) },
            enabled = lower != null,
            modifier = Modifier.size(Spacing.MinTouchTarget),
        ) {
            Icon(SetsmithIcons.Remove, contentDescription = stringResource(R.string.settings_drop_step_lower, percent))
        }
        IconButton(
            onClick = { raise?.let(onChange) },
            enabled = raise != null,
            modifier = Modifier.size(Spacing.MinTouchTarget),
        ) {
            Icon(SetsmithIcons.Add, contentDescription = stringResource(R.string.settings_drop_step_raise, percent))
        }
        val removeLabel = stringResource(R.string.settings_drop_step_remove_description, percent)
        TextButton(
            onClick = { remove?.let(onChange) },
            enabled = remove != null,
            modifier =
                Modifier
                    .heightIn(min = Spacing.MinTouchTarget)
                    .semantics { contentDescription = removeLabel },
        ) {
            Text(stringResource(R.string.settings_drop_step_remove))
        }
    }
}
