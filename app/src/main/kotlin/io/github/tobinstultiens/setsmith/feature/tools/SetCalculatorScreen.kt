package io.github.tobinstultiens.setsmith.feature.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.PercentageRow
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCalculator
import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** Percent steps of the custom percentage field. */
private const val PERCENT_INCREMENT = 1.0

/**
 * The set calculator of one exercise: a maximum (typed, or filled from the exercise's best estimated 1RM or heaviest
 * weight) and the weights of 50% to 100% of it and of a custom percentage, in the weight unit of the exercise. A row
 * can be chosen to add it to the workout as a set (exercises with weight and reps).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetCalculatorScreen(
    state: SetCalculatorUiState,
    onBackClick: () -> Unit,
    onMaximumChange: (Double) -> Unit,
    onUseBestEstimate: () -> Unit,
    onUseHeaviest: () -> Unit,
    onCustomPercentChange: (Double) -> Unit,
    onRoundingChange: (RoundingStep) -> Unit,
    onRowClick: (row: String) -> Unit,
    onAddRepsChange: (Double) -> Unit,
    onAddClick: () -> Unit,
    onAddedShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    AddedSetNotice(state.added, state.unitSystem, snackbarHostState, onAddedShown)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.calc_set_title, state.exerciseName)) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
        // The panel is the bottom bar, so the snackbar of an added set shows above it and never covers its button.
        bottomBar = {
            if (!state.isLoading && state.canAddSets) {
                AddToWorkoutPanel(
                    selectedWeight = state.selectedWeight,
                    unitSystem = state.unitSystem,
                    addReps = state.addReps,
                    canAdd = state.canAdd,
                    onAddRepsChange = onAddRepsChange,
                    onAddClick = onAddClick,
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (!state.isLoading) {
                SetCalculatorContent(
                    state = state,
                    onMaximumChange = onMaximumChange,
                    onUseBestEstimate = onUseBestEstimate,
                    onUseHeaviest = onUseHeaviest,
                    onCustomPercentChange = onCustomPercentChange,
                    onRoundingChange = onRoundingChange,
                    onRowClick = onRowClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SetCalculatorContent(
    state: SetCalculatorUiState,
    onMaximumChange: (Double) -> Unit,
    onUseBestEstimate: () -> Unit,
    onUseHeaviest: () -> Unit,
    onCustomPercentChange: (Double) -> Unit,
    onRoundingChange: (RoundingStep) -> Unit,
    onRowClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val weightText = rememberWeightText(state.unitSystem)
    val choose: ((String) -> Unit)? = onRowClick.takeIf { state.canAddSets }
    LazyColumn(modifier = modifier.fillMaxWidth()) {
        item(key = "inputs") {
            Column(
                modifier = Modifier.padding(Spacing.Lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                LabelledStepper(
                    value = state.maximum,
                    onValueChange = onMaximumChange,
                    increment = state.weightIncrement,
                    label = stringResource(R.string.calc_maximum_label),
                    unit = weightUnitLabel(state.unitSystem),
                )
                MaximumSource(
                    text =
                        state.bestEstimate?.let { stringResource(R.string.calc_use_best_estimate, weightText(it)) }
                            ?: stringResource(R.string.calc_source_best_estimate),
                    unavailable = stringResource(R.string.calc_no_estimate),
                    isAvailable = state.bestEstimate != null,
                    onClick = onUseBestEstimate,
                )
                MaximumSource(
                    text =
                        state.heaviest?.let { stringResource(R.string.calc_use_heaviest, weightText(it)) }
                            ?: stringResource(R.string.calc_source_heaviest),
                    unavailable = stringResource(R.string.calc_no_heaviest),
                    isAvailable = state.heaviest != null,
                    onClick = onUseHeaviest,
                )
                RoundingChoice(state.rounding, state.unitSystem, onRoundingChange)
                LabelledStepper(
                    value = state.customPercent,
                    onValueChange = onCustomPercentChange,
                    increment = PERCENT_INCREMENT,
                    label = stringResource(R.string.calc_custom_label),
                    unit = stringResource(R.string.calc_percent_row, ""),
                )
                if (state.isCustomInvalid) {
                    Text(
                        text = stringResource(R.string.calc_custom_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
        percentageRows(state, weightText, choose)
    }
}

/** A button that fills the maximum from one source; while the source has no data it is disabled and says why. */
@Composable
private fun MaximumSource(
    text: String,
    unavailable: String,
    isAvailable: Boolean,
    onClick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
        OutlinedButton(
            onClick = onClick,
            enabled = isAvailable,
            modifier = Modifier.fillMaxWidth().heightIn(min = Spacing.MinTouchTarget),
        ) {
            Text(text)
        }
        if (!isAvailable) {
            Text(
                text = unavailable,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun LazyListScope.percentageRows(
    state: SetCalculatorUiState,
    weightText: (Double) -> String,
    choose: ((String) -> Unit)?,
) {
    if (state.rows.isEmpty()) {
        item(key = "empty") {
            Text(
                text = stringResource(R.string.calc_empty_set),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(Spacing.Lg),
            )
        }
        return
    }
    item(key = "header") { SectionHeader(stringResource(R.string.calc_percentages_title)) }
    items(state.rows, key = { it.percent }) { row ->
        val id = SetCalculatorRows.standard(row.percent)
        PercentageWeightRow(row, state.selectedRow == id, weightText, choose?.let { { it(id) } }, isCustom = false)
    }
    state.customRow?.let { row ->
        item(key = SetCalculatorRows.CUSTOM) {
            PercentageWeightRow(
                row = row,
                isSelected = state.selectedRow == SetCalculatorRows.CUSTOM,
                weightText = weightText,
                onClick = choose?.let { { it(SetCalculatorRows.CUSTOM) } },
                isCustom = true,
            )
        }
    }
}

@Composable
private fun PercentageWeightRow(
    row: PercentageRow,
    isSelected: Boolean,
    weightText: (Double) -> String,
    onClick: (() -> Unit)?,
    isCustom: Boolean,
) {
    val percent = rememberNumberText().format(row.percent)
    WeightRow(
        label =
            if (isCustom) {
                stringResource(R.string.calc_custom_row, percent)
            } else {
                stringResource(R.string.calc_percent_row, percent)
            },
        weight = weightText(row.weight),
        isSelected = isSelected,
        onClick = onClick,
    )
}

@PreviewLightDark
@Composable
private fun SetCalculatorScreenPreview() {
    val rows = SetCalculator.rows(73.26, RoundingStep.NONE)
    SetsmithTheme {
        SetCalculatorScreen(
            state =
                SetCalculatorUiState(
                    isLoading = false,
                    exerciseName = "Bench press",
                    unitSystem = UnitSystem.METRIC,
                    maximum = 73.26,
                    bestEstimate = 73.26,
                    heaviest = null,
                    rows = rows,
                    selectedRow = SetCalculatorRows.standard(75.0),
                    selectedWeight = rows.first { it.percent == 75.0 }.weight,
                    canAddSets = true,
                ),
            onBackClick = {},
            onMaximumChange = {},
            onUseBestEstimate = {},
            onUseHeaviest = {},
            onCustomPercentChange = {},
            onRoundingChange = {},
            onRowClick = {},
            onAddRepsChange = {},
            onAddClick = {},
            onAddedShown = {},
        )
    }
}
