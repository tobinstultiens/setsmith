package io.github.tobinstultiens.setsmith.feature.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import io.github.tobinstultiens.setsmith.core.domain.calc.EstimatedRecord
import io.github.tobinstultiens.setsmith.core.domain.calc.OneRepMaxCalculator
import io.github.tobinstultiens.setsmith.core.domain.calc.OneRepMaxResult
import io.github.tobinstultiens.setsmith.core.domain.calc.Stepping
import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * The 1RM calculator of one exercise: a weight and reps give the estimated 1RM and the table of 2RM to 15RM, in the
 * weight unit of the exercise. A row can be chosen to add it to the workout as a set (exercises with weight and reps).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OneRepMaxCalculatorScreen(
    state: OneRepMaxCalculatorUiState,
    onBackClick: () -> Unit,
    onWeightChange: (Double) -> Unit,
    onRepsChange: (Double) -> Unit,
    onRoundingChange: (RoundingStep) -> Unit,
    onRowClick: (rowReps: Int) -> Unit,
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
                title = { Text(stringResource(R.string.calc_one_rep_max_title, state.exerciseName)) },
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
                OneRepMaxContent(
                    state = state,
                    onWeightChange = onWeightChange,
                    onRepsChange = onRepsChange,
                    onRoundingChange = onRoundingChange,
                    onRowClick = onRowClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun OneRepMaxContent(
    state: OneRepMaxCalculatorUiState,
    onWeightChange: (Double) -> Unit,
    onRepsChange: (Double) -> Unit,
    onRoundingChange: (RoundingStep) -> Unit,
    onRowClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val weightText = rememberWeightText(state.unitSystem)
    val choose: ((Int) -> Unit)? = onRowClick.takeIf { state.canAddSets }
    LazyColumn(modifier = modifier.fillMaxWidth()) {
        item(key = "inputs") {
            Column(
                modifier = Modifier.padding(Spacing.Lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                LabelledStepper(
                    value = state.weight,
                    onValueChange = onWeightChange,
                    increment = state.weightIncrement,
                    label = stringResource(R.string.calc_weight_label),
                    unit = weightUnitLabel(state.unitSystem),
                )
                LabelledStepper(
                    value = state.reps.toDouble(),
                    onValueChange = onRepsChange,
                    increment = Stepping.REPS_INCREMENT,
                    label = stringResource(R.string.calc_reps_label),
                    unit = null,
                )
                Text(
                    text = stringResource(R.string.calc_reps_note, OneRepMaxCalculator.MAX_REPS),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                RoundingChoice(state.rounding, state.unitSystem, onRoundingChange)
            }
        }
        val result = state.result
        if (result == null) {
            item(key = "empty") {
                Box(modifier = Modifier.fillMaxWidth().padding(Spacing.Lg)) {
                    Text(
                        text = stringResource(R.string.calc_empty_one_rep_max),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            resultRows(state, result, weightText, choose)
        }
    }
}

private fun LazyListScope.resultRows(
    state: OneRepMaxCalculatorUiState,
    result: OneRepMaxResult,
    weightText: (Double) -> String,
    choose: ((Int) -> Unit)?,
) {
    item(key = "estimate-header") { SectionHeader(stringResource(R.string.calc_estimated_title)) }
    item(key = "estimate") {
        WeightRow(
            label = stringResource(R.string.calc_row_one_rep_max),
            weight = weightText(result.oneRepMax),
            isSelected = state.selectedReps == 1,
            onClick = choose?.let { { it(1) } },
            isEmphasised = true,
        )
    }
    item(key = "table-header") { SectionHeader(stringResource(R.string.calc_table_title)) }
    items(result.table, key = { it.reps }) { line: EstimatedRecord ->
        WeightRow(
            label = stringResource(R.string.calc_row_reps, line.reps),
            weight = weightText(line.weightKg),
            isSelected = state.selectedReps == line.reps,
            onClick = choose?.let { { it(line.reps) } },
        )
    }
}

@PreviewLightDark
@Composable
private fun OneRepMaxCalculatorScreenPreview() {
    val result = OneRepMaxCalculator.result(59.0, 8, RoundingStep.NONE)
    SetsmithTheme {
        OneRepMaxCalculatorScreen(
            state =
                OneRepMaxCalculatorUiState(
                    isLoading = false,
                    exerciseName = "Bench press",
                    unitSystem = UnitSystem.METRIC,
                    weight = 59.0,
                    reps = 8,
                    result = result,
                    selectedReps = 5,
                    selectedWeight = result?.table?.first { it.reps == 5 }?.weightKg,
                    canAddSets = true,
                ),
            onBackClick = {},
            onWeightChange = {},
            onRepsChange = {},
            onRoundingChange = {},
            onRowClick = {},
            onAddRepsChange = {},
            onAddClick = {},
            onAddedShown = {},
        )
    }
}
