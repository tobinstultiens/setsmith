package io.github.tobinstultiens.setsmith.feature.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.DefaultPlates
import io.github.tobinstultiens.setsmith.core.domain.model.Plate
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * The plates of the plate calculator (TLS-03), one unit at a time: each plate with its colour, weight, how many are
 * owned and whether it is a default or an own plate. The switch at the end of a row turns the plate on or off; the
 * rest of the row opens the editor. "Add plate" adds an own plate; "Restore defaults" (in the menu, after a question)
 * puts the default set of the unit back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlatesScreen(
    state: PlatesUiState,
    onBackClick: () -> Unit,
    actions: PlatesActions,
    modifier: Modifier = Modifier,
) {
    val unitLabel = weightUnitLabel(state.unit)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.plates_title)) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = { PlatesMenu(actions.onRestoreClick) },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            UnitTabs(state.unit, actions.onUnitChange)
            if (!state.isLoading) {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    item(key = "header") {
                        SectionHeader(
                            title = stringResource(R.string.plates_title),
                            action = {
                                TextButton(
                                    onClick = actions.onAddClick,
                                    modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
                                ) { Text(stringResource(R.string.plates_add)) }
                            },
                        )
                    }
                    items(state.plates, key = { it.id }) { plate -> PlateRow(plate, actions) }
                    item(key = "note") {
                        Text(
                            text = stringResource(R.string.plates_list_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(Spacing.Lg),
                        )
                    }
                }
            }
        }
    }
    state.editor?.let { PlateEditorDialog(it, state.unit, actions.editor) }
    if (state.isRestoreConfirmOpen) {
        ConfirmationDialog(
            title = stringResource(R.string.plates_restore_title, unitLabel),
            message = stringResource(R.string.plates_restore_message, unitLabel),
            confirmLabel = stringResource(R.string.plates_restore_confirm),
            dismissLabel = stringResource(R.string.action_cancel),
            onConfirm = actions.onRestoreConfirm,
            onDismiss = actions.onRestoreDismiss,
        )
    }
}

@Composable
private fun PlatesMenu(onRestoreClick: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(SetsmithIcons.MoreVert, contentDescription = stringResource(R.string.action_more_options))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.plates_restore_defaults)) },
                onClick = {
                    expanded = false
                    onRestoreClick()
                },
            )
        }
    }
}

@Composable
internal fun UnitTabs(
    selected: UnitSystem,
    onSelect: (UnitSystem) -> Unit,
) {
    PrimaryTabRow(selectedTabIndex = UnitSystem.entries.indexOf(selected)) {
        UnitSystem.entries.forEach { unit ->
            Tab(
                selected = unit == selected,
                onClick = { onSelect(unit) },
                modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
                text = { Text(weightUnitLabel(unit)) },
            )
        }
    }
}

/**
 * One plate: the colour, the weight and a line with the quantity and whether it is a default plate open the editor;
 * the switch is its own 48 dp target with the role of a switch, named by the weight for TalkBack.
 */
@Composable
private fun PlateRow(
    plate: Plate,
    actions: PlatesActions,
) {
    val weightText = rememberWeightText(plate.unit)
    val weight = weightText(plate.weight)
    val kind = stringResource(if (plate.isDefault) R.string.plates_row_default else R.string.plates_row_custom)
    val summary =
        stringResource(R.string.plates_row_summary, stringResource(R.string.plates_row_owned, plate.quantity), kind)
    val editLabel = stringResource(R.string.plates_row_edit)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier =
                    Modifier
                        .weight(1f)
                        .clickable(onClickLabel = editLabel, role = Role.Button) { actions.onEditClick(plate.id) }
                        .heightIn(min = Spacing.MinTouchTarget)
                        .padding(start = Spacing.Lg, top = Spacing.Sm, bottom = Spacing.Sm, end = Spacing.Sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
            ) {
                CategoryMarker(Color(plate.color))
                Column {
                    Text(weight, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box(
                modifier =
                    Modifier
                        .size(width = SwitchTargetWidth, height = Spacing.MinTouchTarget)
                        .toggleable(
                            value = plate.isEnabled,
                            role = Role.Switch,
                            onValueChange = { actions.onEnabledChange(plate.id, it) },
                        ).semantics { contentDescription = weight },
                contentAlignment = Alignment.Center,
            ) {
                // The box is the tap target; the switch only shows the state.
                Switch(checked = plate.isEnabled, onCheckedChange = null)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** Width of the tap target of a plate's switch: the switch and some room around it. */
private val SwitchTargetWidth = Spacing.MinTouchTarget + Spacing.Xl + Spacing.Sm

@PreviewLightDark
@Composable
private fun PlatesScreenPreview() {
    SetsmithTheme {
        PlatesScreen(
            state =
                PlatesUiState(
                    isLoading = false,
                    unit = UnitSystem.METRIC,
                    plates =
                        DefaultPlates
                            .platesOf(UnitSystem.METRIC)
                            .mapIndexed { index, plate -> plate.copy(id = index + 1L, isEnabled = index != 2) },
                ),
            onBackClick = {},
            actions = PlatesActions(),
        )
    }
}
