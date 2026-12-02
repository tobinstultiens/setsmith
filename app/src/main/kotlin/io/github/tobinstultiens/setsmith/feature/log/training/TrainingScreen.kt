package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.component.NumberStepper
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.component.SetRow
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.unitLabels
import java.time.LocalDate

private enum class TrainingTab(
    val title: Int,
) {
    Track(R.string.training_tab_track),
    History(R.string.training_tab_history),
    Graph(R.string.training_tab_graph),
}

private const val REPS_INCREMENT = 1.0

/** The training screen of one exercise: the exercise in the top bar and the tabs Track, History and Graph. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainingScreen(
    state: TrainingUiState,
    onBackClick: () -> Unit,
    onWeightChange: (Double) -> Unit,
    onRepsChange: (Double) -> Unit,
    onSaveClick: () -> Unit,
    onClearClick: () -> Unit,
    onUpdateClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onDeleteConfirm: () -> Unit,
    onDeleteDismiss: () -> Unit,
    onSetClick: (setId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(state.exerciseName) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                TrainingTab.entries.forEachIndexed { index, tab ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
                        text = { Text(stringResource(tab.title)) },
                    )
                }
            }
            when (TrainingTab.entries[selectedTab]) {
                TrainingTab.Track -> {
                    if (!state.isLoading) {
                        TrackTab(
                            state = state,
                            onWeightChange = onWeightChange,
                            onRepsChange = onRepsChange,
                            onSaveClick = onSaveClick,
                            onClearClick = onClearClick,
                            onUpdateClick = onUpdateClick,
                            onDeleteClick = onDeleteClick,
                            onSetClick = onSetClick,
                        )
                    }
                }

                TrainingTab.History, TrainingTab.Graph -> {
                    ComingSoon()
                }
            }
        }
    }
    if (state.isConfirmingDelete) {
        ConfirmationDialog(
            title = stringResource(R.string.training_delete_title),
            message = stringResource(R.string.training_delete_message),
            confirmLabel = stringResource(R.string.training_delete),
            dismissLabel = stringResource(R.string.action_cancel),
            onConfirm = onDeleteConfirm,
            onDismiss = onDeleteDismiss,
        )
    }
}

@Composable
private fun ComingSoon() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.placeholder_coming_soon),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TrackTab(
    state: TrainingUiState,
    onWeightChange: (Double) -> Unit,
    onRepsChange: (Double) -> Unit,
    onSaveClick: () -> Unit,
    onClearClick: () -> Unit,
    onUpdateClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onSetClick: (Long) -> Unit,
) {
    val formatter = rememberFormatter(state.unitSystem)
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item(key = "input") {
            // The fields are chosen by exercise type; the other types arrive with LOG-05.
            when (state.exerciseType) {
                ExerciseType.WEIGHT_AND_REPS -> {
                    WeightAndRepsFields(
                        state = state,
                        onWeightChange = onWeightChange,
                        onRepsChange = onRepsChange,
                        onSaveClick = onSaveClick,
                        onClearClick = onClearClick,
                        onUpdateClick = onUpdateClick,
                        onDeleteClick = onDeleteClick,
                    )
                }

                null -> {}

                else -> {
                    UnsupportedType()
                }
            }
        }
        val type = state.exerciseType
        if (type == ExerciseType.WEIGHT_AND_REPS && state.sets.isNotEmpty()) {
            item(key = "header") { SectionHeader(stringResource(R.string.training_sets_header)) }
            items(state.sets, key = { it.set.id }) { numbered ->
                SetRow(
                    number = numbered.number,
                    summary = formatter.format(numbered.set, type),
                    onClick = { onSetClick(numbered.set.id) },
                    isSelected = numbered.set.id == state.selectedSetId,
                )
            }
        }
    }
}

@Composable
private fun rememberFormatter(unitSystem: UnitSystem): SetFormatter {
    val locale = LocalLocale.current.platformLocale
    val labels = unitLabels()
    return remember(unitSystem, locale, labels) { SetFormatter(unitSystem, locale, labels) }
}

@Composable
private fun UnsupportedType() {
    Text(
        text = stringResource(R.string.training_type_unavailable),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(Spacing.Lg),
    )
}

@Composable
private fun WeightAndRepsFields(
    state: TrainingUiState,
    onWeightChange: (Double) -> Unit,
    onRepsChange: (Double) -> Unit,
    onSaveClick: () -> Unit,
    onClearClick: () -> Unit,
    onUpdateClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val unit =
        stringResource(
            if (state.unitSystem == UnitSystem.METRIC) R.string.unit_kilograms else R.string.unit_pounds,
        )
    Column(
        modifier = Modifier.fillMaxWidth().padding(Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        FieldRow(label = stringResource(R.string.training_weight_label, unit)) {
            NumberStepper(
                value = state.weight,
                onValueChange = onWeightChange,
                increment = state.weightIncrement,
                label = stringResource(R.string.training_weight),
            )
        }
        FieldRow(label = stringResource(R.string.training_reps_label)) {
            NumberStepper(
                value = state.reps.toDouble(),
                onValueChange = onRepsChange,
                increment = REPS_INCREMENT,
                label = stringResource(R.string.training_reps),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            if (state.isEditing) {
                Button(
                    onClick = onUpdateClick,
                    enabled = state.canSave,
                    modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
                ) { Text(stringResource(R.string.training_update)) }
                OutlinedButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.training_delete)) }
            } else {
                Button(
                    onClick = onSaveClick,
                    enabled = state.canSave,
                    modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
                ) { Text(stringResource(R.string.training_save)) }
                OutlinedButton(
                    onClick = onClearClick,
                    modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
                ) { Text(stringResource(R.string.training_clear)) }
            }
        }
    }
}

@Composable
private fun FieldRow(
    label: String,
    field: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        field()
    }
}

@PreviewLightDark
@Composable
private fun TrainingScreenPreview() {
    val date = LocalDate.of(2026, 12, 2)
    SetsmithTheme {
        TrainingScreen(
            state =
                TrainingUiState(
                    isLoading = false,
                    exerciseName = "Barbell Bench Press",
                    exerciseType = ExerciseType.WEIGHT_AND_REPS,
                    weight = 82.5,
                    reps = 8,
                    canSave = true,
                    selectedSetId = 2,
                    sets =
                        listOf(
                            NumberedSet(1, WorkoutSet(id = 1, exerciseId = 1, date = date, weightKg = 80.0, reps = 8)),
                            NumberedSet(2, WorkoutSet(id = 2, exerciseId = 1, date = date, weightKg = 82.5, reps = 6)),
                        ),
                ),
            onBackClick = {},
            onWeightChange = {},
            onRepsChange = {},
            onSaveClick = {},
            onClearClick = {},
            onUpdateClick = {},
            onDeleteClick = {},
            onDeleteConfirm = {},
            onDeleteDismiss = {},
            onSetClick = {},
        )
    }
}
