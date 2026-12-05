package io.github.tobinstultiens.setsmith.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** Opacity of the text of an option that cannot be changed now. */
private const val DISABLED_ALPHA = 0.38f

/** The text of a row: its title and one line under it, which is the reason while the option is disabled. */
@Composable
internal fun RowText(
    title: String,
    summary: String?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.alpha(if (enabled) 1f else DISABLED_ALPHA)) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
        if (summary != null) {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * An option that is on or off: the whole row toggles it, so TalkBack reads it as one switch with its state. While
 * it is not [enabled] the row shows [disabledReason] (one line) instead of [summary].
 */
@Composable
internal fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    disabledReason: String? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        RowText(title, if (enabled) summary else disabledReason ?: summary, enabled, Modifier.weight(1f))
        // The row is the tap target; the switch only shows the state.
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
    RowDivider()
}

/** One choice of a [ChoiceRow]. */
internal data class Choice<T>(
    val value: T,
    val label: String,
)

/** An option with a few choices: the row shows the chosen one and opens a menu with all of them. */
@Composable
internal fun <T> ChoiceRow(
    title: String,
    choices: List<Choice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    disabledReason: String? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val current = choices.firstOrNull { it.value == selected }?.label.orEmpty()
    Box(modifier = modifier) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(enabled = enabled, role = Role.DropdownList) { expanded = true }
                    .heightIn(min = Spacing.MinTouchTarget)
                    .padding(horizontal = Spacing.Lg, vertical = Spacing.Md)
                    .semantics(mergeDescendants = true) { stateDescription = current },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowText(
                title = title,
                summary = if (enabled) summary ?: current else disabledReason ?: current,
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for (choice in choices) {
                DropdownMenuItem(
                    text = { Text(choice.label) },
                    onClick = {
                        expanded = false
                        onSelect(choice.value)
                    },
                    modifier = Modifier.semantics { this.selected = choice.value == selected },
                )
            }
        }
    }
    RowDivider()
}

/** An entry that opens another screen, or runs an action; [summary] says what it does. */
@Composable
internal fun LinkRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
) {
    RowText(
        title = title,
        summary = summary,
        enabled = enabled,
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
    )
    RowDivider()
}

/**
 * A number changed in steps with a minus and a plus button: the buttons stop at [canDecrease] and [canIncrease], so
 * no value outside the limits can be reached. [value] is what the row shows and TalkBack reads.
 */
@Composable
internal fun StepperRow(
    title: String,
    value: String,
    stepper: Stepper,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disabledReason: String? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = Spacing.Lg, end = Spacing.Sm)
                .semantics(mergeDescendants = true) {
                    stateDescription = value
                    if (!enabled) disabled()
                },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowText(
            title = title,
            summary = if (enabled) value else disabledReason ?: value,
            enabled = enabled,
            modifier = Modifier.weight(1f).padding(vertical = Spacing.Md),
        )
        IconButton(onClick = stepper.onDecrease, enabled = enabled && stepper.canDecrease) {
            Icon(SetsmithIcons.Remove, contentDescription = stepper.decreaseLabel)
        }
        IconButton(onClick = stepper.onIncrease, enabled = enabled && stepper.canIncrease) {
            Icon(SetsmithIcons.Add, contentDescription = stepper.increaseLabel)
        }
    }
    RowDivider()
}

/** The two buttons of a [StepperRow], with the limits that disable them and the words TalkBack reads. */
internal data class Stepper(
    val decreaseLabel: String,
    val increaseLabel: String,
    val canDecrease: Boolean,
    val canIncrease: Boolean,
    val onDecrease: () -> Unit,
    val onIncrease: () -> Unit,
)

@Composable
internal fun RowDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}
