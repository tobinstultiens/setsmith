package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.equipmentLabel

/** The test tag of the row of equipment chips. */
internal const val PICKER_EQUIPMENT_ROW_TAG = "picker-equipment-row"

/** The test tag of the chip for [choice], "all" for null. */
internal fun equipmentChipTag(choice: EquipmentChoice?) = "picker-equipment-chip-${choice?.name ?: "all"}"

/** The test tag of the message shown when the chosen chips leave nothing. */
internal const val PICKER_EQUIPMENT_EMPTY_TAG = "picker-equipment-empty"

/**
 * The row of equipment chips under the search field (EQP-03, board `docs/design/equipment/picker/Main.dc.html`):
 * "All", then the six kinds and "Other", each with its number, on one line that scrolls sideways. A chosen chip is
 * filled in the accent colour. When the row first appears it scrolls so the first chosen chip is in view, as a
 * remembered choice may be off the screen's edge. TalkBack reads each chip as its name, its number and whether it is
 * selected.
 */
@Composable
internal fun EquipmentChipRow(
    chips: List<EquipmentChipUi>,
    onChipClick: (EquipmentChoice?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    // Where each chip starts and ends in the row, in px, once it is placed.
    val places = remember { mutableStateMapOf<Int, IntRange>() }
    var scrolledToChoice by rememberSaveable { mutableStateOf(false) }
    val firstChosen = chips.indexOfFirst { it.isSelected }
    val edge = with(LocalDensity.current) { Spacing.Lg.roundToPx() }
    LaunchedEffect(firstChosen, places[firstChosen]) {
        val place = places[firstChosen] ?: return@LaunchedEffect
        if (!scrolledToChoice) {
            scrolledToChoice = true
            if (place.last + edge > scroll.viewportSize) scroll.scrollTo(place.first - edge)
        }
    }
    val groupName = stringResource(R.string.picker_equipment_group)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(PICKER_EQUIPMENT_ROW_TAG)
                .semantics { contentDescription = groupName }
                .horizontalScroll(scroll)
                .padding(ROW_PADDING),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        chips.forEachIndexed { index, chip ->
            EquipmentChip(
                chip = chip,
                onClick = { onChipClick(chip.choice) },
                modifier =
                    Modifier.onPlaced {
                        val start = it.positionInParent().x.toInt()
                        places[index] = start until start + it.size.width
                    },
            )
        }
    }
}

@Composable
private fun EquipmentChip(
    chip: EquipmentChipUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = equipmentChoiceLabel(chip.choice)
    val description = pluralStringResource(R.plurals.picker_equipment_chip, chip.count, label, chip.count)
    val colors = MaterialTheme.colorScheme
    val container = if (chip.isSelected) colors.primary else colors.surface
    val content = if (chip.isSelected) colors.onPrimary else colors.onSurface
    val border = if (chip.isSelected) colors.primary else colors.outline
    val interaction = remember { MutableInteractionSource() }
    // The touch target is 48 dp high around the 32 dp pill. No role, as the effort choices: TalkBack reads
    // "Dumbbell, 47 exercises, selected" or "..., not selected", and a chosen chip can be tapped again to drop it.
    Box(
        modifier =
            modifier
                .testTag(equipmentChipTag(chip.choice))
                .selectable(
                    selected = chip.isSelected,
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick,
                ).semantics { contentDescription = description }
                .minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center,
    ) {
        // The texts are only drawn; the chip's description says them.
        val drawnOnly = Modifier.semantics { hideFromAccessibility() }
        Row(
            modifier =
                Modifier
                    .heightIn(min = CHIP_HEIGHT)
                    .clip(CircleShape)
                    .background(container)
                    .border(1.dp, border, CircleShape)
                    .indication(interaction, ripple())
                    .padding(horizontal = Spacing.Md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = content,
                maxLines = 1,
                modifier = drawnOnly,
            )
            Text(
                text = chip.count.toString(),
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = content,
                maxLines = 1,
                modifier = drawnOnly,
            )
        }
    }
}

/** The name on a chip: "All" for null, "Other" for exercises without equipment, else the equipment's name. */
@Composable
internal fun equipmentChoiceLabel(choice: EquipmentChoice?): String =
    when (val equipment = choice?.equipment) {
        null -> {
            stringResource(
                if (choice == EquipmentChoice.OTHER) R.string.picker_equipment_other else R.string.picker_equipment_all,
            )
        }

        else -> {
            stringResource(equipmentLabel(equipment))
        }
    }

/**
 * Said in place of a list when the chosen chips leave nothing of it (EQP-03): one line, and under it the action that
 * shows all equipment again.
 */
@Composable
internal fun EquipmentEmptyMessage(onShowAll: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(Spacing.Lg).testTag(PICKER_EQUIPMENT_EMPTY_TAG),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.picker_equipment_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onShowAll) { Text(stringResource(R.string.picker_equipment_show_all)) }
    }
}

// The pill of the board, 32 dp high; the row keeps the screen's edge padding at its ends and 8 dp under it.
private val CHIP_HEIGHT = 32.dp
private val ROW_PADDING = PaddingValues(start = Spacing.Lg, end = Spacing.Lg, bottom = Spacing.Xs)
