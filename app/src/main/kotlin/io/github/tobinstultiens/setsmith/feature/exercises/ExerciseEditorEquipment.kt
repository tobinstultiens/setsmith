package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.label

/**
 * The equipment of the exercise (EQP-02), between the category and "What you log": the six kinds as a wrapping row of
 * chips, any number chosen, also none, and the line that says what none means. A chosen chip looks like the chosen
 * category chip. The group is named "Equipment" and each chip is read with its name and whether it is selected.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EquipmentChips(
    chosen: Set<Equipment>,
    onToggle: (Equipment) -> Unit,
) {
    val group = stringResource(R.string.exercise_equipment)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        SectionLabel(group)
        FlowRow(
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = group },
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            for (kind in Equipment.entries) EquipmentChip(kind, kind in chosen) { onToggle(kind) }
        }
        Text(
            text = stringResource(R.string.exercise_equipment_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EquipmentChip(
    kind: Equipment,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val state =
        stringResource(if (selected) R.string.exercise_equipment_selected else R.string.exercise_equipment_not_selected)
    Box(
        modifier =
            Modifier
                .heightIn(min = Spacing.MinTouchTarget)
                .chipLook(selected)
                .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() })
                .semantics { stateDescription = state }
                .padding(horizontal = Spacing.Md),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(kind.label()),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color =
                if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
