package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.component.OneLineTopBar
import io.github.tobinstultiens.setsmith.core.ui.component.TopBarAction
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** Quarter turn of the back arrow, which then points up (and the opposite turn points down). */
private const val ARROW_UP_DEGREES = 90f

/** The callbacks of the manage screen, grouped so the screen's signature stays readable. */
data class ManageMeasurementsActions(
    val onBack: () -> Unit,
    val onReset: (Long) -> Unit,
    val onEnabledChange: (id: Long, enabled: Boolean) -> Unit,
    val onMove: (id: Long, by: Int) -> Unit,
    val onAdd: (name: String, unit: MeasurementUnit, customUnit: String) -> Unit,
)

/**
 * Every measurement: shown in the tracker or not, its place in the order, and adding new ones. Tapping a row opens a
 * menu with "Reset", which deletes the measurement's entries after a confirmation.
 */
@Composable
fun ManageMeasurementsScreen(
    state: ManageMeasurementsUiState,
    actions: ManageMeasurementsActions,
    modifier: Modifier = Modifier,
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            OneLineTopBar(
                title = stringResource(R.string.body_manage_measurements),
                navigationIcon = { BackButton(actions.onBack) },
                actions =
                    listOf(
                        TopBarAction(
                            icon = SetsmithIcons.Add,
                            description = stringResource(R.string.body_add_measurement),
                            onClick = { adding = true },
                        ),
                    ),
            )
        },
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
            items(state.measurements, key = { it.id }) { row -> ManagedMeasurementItem(row, actions) }
        }
    }
    if (adding) {
        AddMeasurementDialog(
            onAdd = { name, unit, customUnit ->
                adding = false
                actions.onAdd(name, unit, customUnit)
            },
            onDismiss = { adding = false },
        )
    }
}

@Composable
private fun ManagedMeasurementItem(
    row: ManagedMeasurementRow,
    actions: ManageMeasurementsActions,
) {
    var confirmReset by rememberSaveable(row.id) { mutableStateOf(false) }
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(end = Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ManagedMeasurementName(row, onResetClick = { confirmReset = true }, Modifier.weight(1f))
            IconButton(onClick = { actions.onMove(row.id, -1) }, enabled = row.canMoveUp) {
                Icon(
                    SetsmithIcons.ArrowBack,
                    contentDescription = stringResource(R.string.body_move_up, row.name),
                    modifier = Modifier.rotate(ARROW_UP_DEGREES),
                )
            }
            IconButton(onClick = { actions.onMove(row.id, 1) }, enabled = row.canMoveDown) {
                Icon(
                    SetsmithIcons.ArrowBack,
                    contentDescription = stringResource(R.string.body_move_down, row.name),
                    modifier = Modifier.rotate(-ARROW_UP_DEGREES),
                )
            }
            val switchDescription = stringResource(R.string.body_show_in_tracker, row.name)
            Switch(
                checked = row.isEnabled,
                onCheckedChange = { actions.onEnabledChange(row.id, it) },
                modifier = Modifier.semantics { contentDescription = switchDescription },
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
    if (confirmReset) {
        ConfirmationDialog(
            title = stringResource(R.string.body_reset_title, row.name),
            message = stringResource(R.string.body_reset_message, row.name),
            confirmLabel = stringResource(R.string.body_reset),
            dismissLabel = stringResource(R.string.body_cancel),
            onConfirm = {
                confirmReset = false
                actions.onReset(row.id)
            },
            onDismiss = { confirmReset = false },
        )
    }
}

/** The name and unit of a measurement; tapping it opens a menu with Reset. */
@Composable
private fun ManagedMeasurementName(
    row: ManagedMeasurementRow,
    onResetClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by rememberSaveable(row.id) { mutableStateOf(false) }
    Box(modifier = modifier) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { menuOpen = true }
                    .heightIn(min = Spacing.MinTouchTarget)
                    .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)
                    .semantics(mergeDescendants = true) {},
        ) {
            Text(text = row.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = unitLabel(row.unit),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.body_reset)) },
                onClick = {
                    menuOpen = false
                    onResetClick()
                },
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun ManageMeasurementsScreenPreview() {
    SetsmithTheme {
        ManageMeasurementsScreen(
            state =
                ManageMeasurementsUiState(
                    isLoading = false,
                    measurements =
                        listOf(
                            ManagedMeasurementRow(
                                1,
                                "Body Weight",
                                ShownUnit(MeasurementUnit.KILOGRAMS),
                                true,
                                false,
                                true,
                            ),
                            ManagedMeasurementRow(2, "Body Fat", ShownUnit(MeasurementUnit.PERCENT), true, true, true),
                            ManagedMeasurementRow(
                                3,
                                "Neck",
                                ShownUnit(MeasurementUnit.CENTIMETRES),
                                false,
                                true,
                                false,
                            ),
                        ),
                ),
            actions = ManageMeasurementsActions({}, {}, { _, _ -> }, { _, _ -> }, { _, _, _ -> }),
        )
    }
}
