package io.github.tobinstultiens.setsmith.feature.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.DefaultPlates
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateCalculator
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateCount
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateResult
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** Test tag of the text line of each plate weight, so tests can count them. */
internal const val PLATE_ROW_TAG = "plateRow"

/**
 * The plate calculator (TLS-03): a target weight and the bar give the plates for each side, drawn as a bar with the
 * plates in their colours and listed as text ("2 × 20 kg"), with the weight per side. A weight that cannot be made
 * shows the closest lower loadable weight and what is missing; a target at or below the bar says so. All weights are
 * in the unit of [PlateCalculatorUiState.unitSystem].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlateCalculatorScreen(
    state: PlateCalculatorUiState,
    onBackClick: () -> Unit,
    onTargetChange: (Double) -> Unit,
    onBarChange: (Double) -> Unit,
    onUseBarForExercise: () -> Unit,
    onUseDefaultBar: () -> Unit,
    onPlatesClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        state.exerciseName?.let { stringResource(R.string.plates_calc_title_exercise, it) }
                            ?: stringResource(R.string.plates_calc_title),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    TextButton(onClick = onPlatesClick, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
                        Text(stringResource(R.string.plates_calc_manage))
                    }
                },
            )
        },
    ) { padding ->
        if (!state.isLoading) {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                item(key = "inputs") {
                    PlateInputs(state, onTargetChange, onBarChange, onUseBarForExercise, onUseDefaultBar)
                }
                resultItems(state)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlateInputs(
    state: PlateCalculatorUiState,
    onTargetChange: (Double) -> Unit,
    onBarChange: (Double) -> Unit,
    onUseBarForExercise: () -> Unit,
    onUseDefaultBar: () -> Unit,
) {
    val unit = weightUnitLabel(state.unitSystem)
    val weightText = rememberWeightText(state.unitSystem)
    Column(modifier = Modifier.padding(Spacing.Lg), verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        LabelledStepper(
            value = state.target,
            onValueChange = onTargetChange,
            increment = state.weightIncrement,
            label = stringResource(R.string.plates_calc_target_label),
            unit = unit,
        )
        LabelledStepper(
            value = state.bar,
            onValueChange = onBarChange,
            increment = state.weightIncrement,
            label = stringResource(R.string.plates_calc_bar_label),
            unit = unit,
        )
        Text(
            text =
                stringResource(
                    when (state.barSource) {
                        BarSource.DEFAULT -> R.string.plates_bar_source_default
                        BarSource.EXERCISE -> R.string.plates_bar_source_exercise
                        BarSource.TYPED -> R.string.plates_bar_source_typed
                    },
                ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.canSaveBar || state.canResetBar) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                if (state.canSaveBar) {
                    TextButton(
                        onClick = onUseBarForExercise,
                        modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
                    ) {
                        Text(stringResource(R.string.plates_bar_use_for_exercise))
                    }
                }
                if (state.canResetBar) {
                    TextButton(onClick = onUseDefaultBar, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
                        Text(stringResource(R.string.plates_bar_use_default, weightText(state.defaultBar)))
                    }
                }
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

private fun LazyListScope.resultItems(state: PlateCalculatorUiState) {
    when (val result = state.result) {
        null -> {
            item(key = "empty") { Note(stringResource(R.string.plates_calc_empty)) }
        }

        is PlateResult.BelowBar -> {
            item(key = "below") {
                val weightText = rememberWeightText(state.unitSystem)
                Note(stringResource(R.string.plates_calc_below_bar, weightText(result.shortBy), weightText(result.bar)))
            }
        }

        is PlateResult.BarOnly -> {
            item(key = "drawing") { SideDrawing(state, emptyList()) }
            item(key = "bar-only") { Note(stringResource(R.string.plates_calc_bar_only)) }
        }

        is PlateResult.Loaded -> {
            loadedItems(state, result)
        }
    }
}

private fun LazyListScope.loadedItems(
    state: PlateCalculatorUiState,
    result: PlateResult.Loaded,
) {
    item(key = "side-header") { SectionHeader(stringResource(R.string.plates_each_side)) }
    item(key = "drawing") { SideDrawing(state, result.plates) }
    items(result.plates, key = { "plate-${it.weight}" }) { plate -> PlateLine(plate, state.unitSystem) }
    item(key = "totals") {
        val weightText = rememberWeightText(state.unitSystem)
        WeightRow(stringResource(R.string.plates_per_side), weightText(result.perSide), false, null)
        if (result.isExact) {
            WeightRow(
                stringResource(R.string.plates_loaded),
                weightText(result.loaded),
                false,
                null,
                isEmphasised = true,
            )
        } else {
            WeightRow(
                label = stringResource(R.string.plates_closest_lower),
                weight = weightText(result.loaded),
                isSelected = false,
                onClick = null,
                isEmphasised = true,
            )
            WeightRow(stringResource(R.string.plates_remainder), weightText(result.remainder), false, null)
        }
        if (!state.hasUsablePlates) Note(stringResource(R.string.plates_calc_no_plates))
    }
}

/** One side of the bar, drawn, with a description that lists the plates for TalkBack. */
@Composable
private fun SideDrawing(
    state: PlateCalculatorUiState,
    plates: List<PlateCount>,
) {
    val weightText = rememberWeightText(state.unitSystem)
    val lines = plates.map { stringResource(R.string.plates_count_weight, it.count, weightText(it.weight)) }
    val description =
        if (lines.isEmpty()) {
            stringResource(R.string.plates_bar_description_empty)
        } else {
            stringResource(R.string.plates_bar_description, lines.joinToString(", "))
        }
    PlateBar(
        plates = plates,
        heaviest = state.heaviestPlate,
        description = description,
        modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
    )
}

/** "2 × 20 kg" with the plate's colour before it; the colour is decoration next to the text. */
@Composable
private fun PlateLine(
    plate: PlateCount,
    unitSystem: UnitSystem,
) {
    val weightText = rememberWeightText(unitSystem)
    Column {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.MinTouchTarget)
                    .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)
                    .testTag(PLATE_ROW_TAG)
                    .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            CategoryMarker(Color(plate.color))
            Text(
                text = stringResource(R.string.plates_count_weight, plate.count, weightText(plate.weight)),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(Spacing.Lg),
    )
}

@PreviewLightDark
@Composable
private fun PlateCalculatorScreenPreview() {
    val target = 102.5
    SetsmithTheme {
        PlateCalculatorScreen(
            state =
                PlateCalculatorUiState(
                    isLoading = false,
                    exerciseName = "Barbell Squat",
                    unitSystem = UnitSystem.METRIC,
                    target = target,
                    bar = 20.0,
                    result = PlateCalculator.calculate(target, 20.0, DefaultPlates.platesOf(UnitSystem.METRIC)),
                    heaviestPlate = 50.0,
                    canResetBar = true,
                ),
            onBackClick = {},
            onTargetChange = {},
            onBarChange = {},
            onUseBarForExercise = {},
            onUseDefaultBar = {},
            onPlatesClick = {},
        )
    }
}
