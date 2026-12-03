package io.github.tobinstultiens.setsmith.feature.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.Stepping
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.NumberStepper
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.unitLabels
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import java.text.NumberFormat

/** The name of the weight unit of [unitSystem]: kg or lb. */
@Composable
internal fun weightUnitLabel(unitSystem: UnitSystem): String =
    if (unitSystem == UnitSystem.METRIC) unitLabels().kilograms else unitLabels().pounds

/** Formats numbers for the calculators: at most two decimals (the rule for weights), in the user's locale. */
internal class NumberText(
    private val format: NumberFormat,
) {
    fun format(value: Double): String = format.format(value)
}

@Composable
internal fun rememberNumberText(): NumberText {
    val locale = LocalLocale.current.platformLocale
    return remember(locale) {
        NumberText(
            NumberFormat.getNumberInstance(locale).apply {
                maximumFractionDigits = UnitConverter.DISPLAY_DECIMALS
                isGroupingUsed = false
            },
        )
    }
}

/** A weight with its unit next to it: `73.26 kg`. */
@Composable
internal fun rememberWeightText(unitSystem: UnitSystem): (Double) -> String {
    val numbers = rememberNumberText()
    val unit = weightUnitLabel(unitSystem)
    return remember(numbers, unit) { { weight: Double -> "${numbers.format(weight)} $unit" } }
}

/** A number field with the unit of the weight (or a percent sign) after it. */
@Composable
internal fun LabelledStepper(
    value: Double,
    onValueChange: (Double) -> Unit,
    increment: Double,
    label: String,
    unit: String?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        NumberStepper(value = value, onValueChange = onValueChange, increment = increment, label = label)
        if (unit != null) Text(unit, style = MaterialTheme.typography.bodyLarge)
    }
}

/** The choice of what results are rounded to, shared by both calculators: no rounding, or the nearest 2.5, 5 or 10. */
@Composable
internal fun RoundingChoice(
    selected: RoundingStep,
    unitSystem: UnitSystem,
    onSelect: (RoundingStep) -> Unit,
    modifier: Modifier = Modifier,
) {
    val numbers = rememberNumberText()
    val unit = weightUnitLabel(unitSystem)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
        Text(
            text = stringResource(R.string.calc_rounding_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            RoundingStep.entries.forEach { choice ->
                val label =
                    choice.step?.let { stringResource(R.string.calc_rounding_step, numbers.format(it), unit) }
                        ?: stringResource(R.string.calc_rounding_none)
                FilterChip(
                    selected = choice == selected,
                    onClick = { onSelect(choice) },
                    label = { Text(label) },
                )
            }
        }
    }
}

/** One result: [label] on the left, the [weight] on the right; tappable to choose it when [onClick] is given. */
@Composable
internal fun WeightRow(
    label: String,
    weight: String,
    isSelected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    isEmphasised: Boolean = false,
) {
    val chosen = stringResource(R.string.calc_row_selected)
    val selectedColor = MaterialTheme.colorScheme.primaryContainer
    Column(modifier = modifier) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(if (isSelected) selectedColor else MaterialTheme.colorScheme.surface)
                    .heightIn(min = Spacing.MinTouchTarget)
                    .then(
                        if (onClick != null) {
                            Modifier.selectable(selected = isSelected, role = Role.Button, onClick = onClick)
                        } else {
                            Modifier
                        },
                    ).padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)
                    .semantics(mergeDescendants = true) { if (isSelected) stateDescription = chosen },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = weight,
                style = if (isEmphasised) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/**
 * The bottom of both calculators: what to do to add a chosen row to the workout. Without a chosen row it says to tap
 * one; with it, the weight, the reps field of the set (empty at first) and the button.
 */
@Composable
internal fun AddToWorkoutPanel(
    selectedWeight: Double?,
    unitSystem: UnitSystem,
    addReps: Int,
    canAdd: Boolean,
    onAddRepsChange: (Double) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val weightText = rememberWeightText(unitSystem)
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            modifier = Modifier.padding(Spacing.Lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            if (selectedWeight == null) {
                Text(
                    text = stringResource(R.string.calc_add_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = stringResource(R.string.calc_add_title, weightText(selectedWeight)),
                    style = MaterialTheme.typography.titleSmall,
                )
                LabelledStepper(
                    value = addReps.toDouble(),
                    onValueChange = onAddRepsChange,
                    increment = Stepping.REPS_INCREMENT,
                    label = stringResource(R.string.calc_add_reps_label),
                    unit = null,
                )
                Button(
                    onClick = onAddClick,
                    enabled = canAdd,
                    modifier = Modifier.fillMaxWidth().heightIn(min = Spacing.MinTouchTarget),
                ) {
                    Text(stringResource(R.string.calc_add_button))
                }
            }
        }
    }
}

/**
 * Shows "Set added" as a snackbar when [added] turns up. The ViewModel is told as soon as it is on screen, so the
 * state is cleared and a rotation does not show it again; a message of a set added right after another replaces it.
 */
@Composable
internal fun AddedSetNotice(
    added: AddedSetUi?,
    unitSystem: UnitSystem,
    snackbarHostState: SnackbarHostState,
    onShown: () -> Unit,
) {
    val weightText = rememberWeightText(unitSystem)
    val message =
        added?.let {
            val resource = if (it.isNewRecord) R.string.calc_added_record else R.string.calc_added
            stringResource(resource, weightText(it.weight), it.reps)
        }
    val currentOnShown by rememberUpdatedState(onShown)
    val currentMessage by rememberUpdatedState(message)
    LaunchedEffect(Unit) {
        snapshotFlow { currentMessage }.filterNotNull().collectLatest {
            currentOnShown()
            snackbarHostState.showSnackbar(it)
        }
    }
}
