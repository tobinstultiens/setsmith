package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.calc.SetError
import io.github.tobinstultiens.setsmith.core.domain.calc.Stepping
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.component.NumberStepper
import io.github.tobinstultiens.setsmith.core.ui.component.TimeEntry
import io.github.tobinstultiens.setsmith.core.ui.component.rememberDragReorderState
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.rememberColumnFormatter
import io.github.tobinstultiens.setsmith.shared.unitLabels
import kotlinx.coroutines.flow.filter
import java.time.LocalDate

private enum class TrainingTab(
    val title: Int,
) {
    Track(R.string.training_tab_track),
    History(R.string.training_tab_history),
    Graph(R.string.training_tab_graph),
}

/** The training screen of one exercise: the exercise in the top bar and the tabs Track, History and Graph. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainingScreen(
    state: TrainingUiState,
    onBackClick: () -> Unit,
    onWeightChange: (Double) -> Unit,
    onRepsChange: (Double) -> Unit,
    onDistanceChange: (Double) -> Unit,
    onDistanceUnitChange: (DistanceUnit) -> Unit,
    onDurationChange: (Long) -> Unit,
    onSaveClick: () -> Unit,
    onClearClick: () -> Unit,
    onUpdateClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onDeleteConfirm: () -> Unit,
    onDeleteDismiss: () -> Unit,
    onSetClick: (setId: Long) -> Unit,
    onCommentClick: (setId: Long) -> Unit,
    onCommentChange: (String) -> Unit,
    onCommentSave: (String) -> Unit,
    onCommentDelete: () -> Unit,
    onCommentDismiss: () -> Unit,
    historyTab: @Composable (showTrack: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    graphTab: @Composable () -> Unit = {},
    onSetCompletedChange: (setId: Long, isCompleted: Boolean) -> Unit = { _, _ -> },
    onExerciseClick: (exerciseId: Long) -> Unit = {},
    onNextExerciseGo: (exerciseId: Long) -> Unit = {},
    onNextExerciseStay: () -> Unit = {},
    onRecordNoticeShown: () -> Unit = {},
    onRecordHistoryClick: (reps: Int) -> Unit = {},
    onRecordsClick: () -> Unit = {},
    onOneRepMaxClick: () -> Unit = {},
    onSetCalculatorClick: () -> Unit = {},
    onPlateCalculatorClick: () -> Unit = {},
    onStatisticsClick: () -> Unit = {},
    reordering: TrainingReorderActions = TrainingReorderActions(),
    notes: TrainingNotesActions = TrainingNotesActions(),
    restTimer: RestTimerActions = RestTimerActions(),
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    // Kept across rotation; the sheet is only composed while open, so it is not read out or found behind the screen.
    var isListOpen by rememberSaveable { mutableStateOf(false) }
    TrainingContent(
        state = state,
        selectedTab = selectedTab,
        onTabClick = { selectedTab = it },
        onExercisesClick = { isListOpen = true },
        onBackClick = onBackClick,
        onWeightChange = onWeightChange,
        onRepsChange = onRepsChange,
        onDistanceChange = onDistanceChange,
        onDistanceUnitChange = onDistanceUnitChange,
        onDurationChange = onDurationChange,
        onSaveClick = onSaveClick,
        onClearClick = onClearClick,
        onUpdateClick = onUpdateClick,
        onDeleteClick = onDeleteClick,
        onSetClick = onSetClick,
        onCommentClick = onCommentClick,
        onSetCompletedChange = onSetCompletedChange,
        onRecordNoticeShown = onRecordNoticeShown,
        onRecordHistoryClick = onRecordHistoryClick,
        onRecordsClick = onRecordsClick,
        onOneRepMaxClick = onOneRepMaxClick,
        onSetCalculatorClick = onSetCalculatorClick,
        onPlateCalculatorClick = onPlateCalculatorClick,
        onStatisticsClick = onStatisticsClick,
        onNotesClick = notes.onOpen,
        onRestTimerClick = restTimer.onOpen,
        reordering = reordering,
        historyTab = historyTab,
        graphTab = graphTab,
        modifier = modifier,
    )
    state.notesPanel?.let { panel -> TrainingNotesSheet(state, panel, notes) }
    if (state.restTimer.isPanelOpen) RestTimerPanelSheet(state.restTimer, restTimer)
    if (state.restTimer.permission == RestTimerPermissionStep.REASON) RestTimerPermissionDialog(restTimer)
    if (isListOpen) {
        ExercisesSheetHost(state, reordering, onExerciseClick) { isListOpen = false }
    }
    state.nextExerciseQuestion?.let { question ->
        NextExerciseDialog(question = question, onGo = onNextExerciseGo, onStay = onNextExerciseStay)
    }
    TrainingDialogs(
        state = state,
        onDeleteConfirm = onDeleteConfirm,
        onDeleteDismiss = onDeleteDismiss,
        onCommentChange = onCommentChange,
        onCommentSave = onCommentSave,
        onCommentDelete = onCommentDelete,
        onCommentDismiss = onCommentDismiss,
    )
}

/** The "Exercises" sheet of the day: closes itself, and opens another exercise unless it is the current one. */
@Composable
private fun ExercisesSheetHost(
    state: TrainingUiState,
    reordering: TrainingReorderActions,
    onExerciseClick: (exerciseId: Long) -> Unit,
    onClose: () -> Unit,
) {
    DayExercisesSheet(
        state = state,
        onDismiss = onClose,
        onExerciseClick = { exerciseId ->
            onClose()
            if (state.dayExercises.none { it.exerciseId == exerciseId && it.isCurrent }) {
                onExerciseClick(exerciseId)
            }
        },
        reordering = reordering,
    )
}

@Composable
private fun TrainingDialogs(
    state: TrainingUiState,
    onDeleteConfirm: () -> Unit,
    onDeleteDismiss: () -> Unit,
    onCommentChange: (String) -> Unit,
    onCommentSave: (String) -> Unit,
    onCommentDelete: () -> Unit,
    onCommentDismiss: () -> Unit,
) {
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
    state.commentDialog?.let { dialog ->
        SetCommentDialog(
            dialog = dialog,
            onCommentChange = onCommentChange,
            onCommentSave = onCommentSave,
            onCommentDelete = onCommentDelete,
            onCommentDismiss = onCommentDismiss,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrainingContent(
    state: TrainingUiState,
    selectedTab: Int,
    onTabClick: (Int) -> Unit,
    onExercisesClick: () -> Unit,
    onBackClick: () -> Unit,
    onWeightChange: (Double) -> Unit,
    onRepsChange: (Double) -> Unit,
    onDistanceChange: (Double) -> Unit,
    onDistanceUnitChange: (DistanceUnit) -> Unit,
    onDurationChange: (Long) -> Unit,
    onSaveClick: () -> Unit,
    onClearClick: () -> Unit,
    onUpdateClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onSetClick: (Long) -> Unit,
    onCommentClick: (Long) -> Unit,
    onSetCompletedChange: (Long, Boolean) -> Unit,
    onRecordNoticeShown: () -> Unit,
    onRecordHistoryClick: (reps: Int) -> Unit,
    onRecordsClick: () -> Unit,
    onOneRepMaxClick: () -> Unit,
    onSetCalculatorClick: () -> Unit,
    onPlateCalculatorClick: () -> Unit,
    onStatisticsClick: () -> Unit,
    onNotesClick: () -> Unit,
    onRestTimerClick: () -> Unit,
    reordering: TrainingReorderActions,
    historyTab: @Composable (showTrack: () -> Unit) -> Unit,
    graphTab: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    RecordNotice(state.recordNotice, state.recordNoticeExerciseName, snackbarHostState, onRecordNoticeShown)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TrainingTopBar(
                state = state,
                onBackClick = onBackClick,
                onExercisesClick = onExercisesClick,
                onRecordsClick = onRecordsClick,
                onStatisticsClick = onStatisticsClick,
                calculators = CalculatorActions(onOneRepMaxClick, onSetCalculatorClick, onPlateCalculatorClick),
                onNotesClick = onNotesClick,
                onRestTimerClick = onRestTimerClick,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TrainingTabs(selectedTab = selectedTab, onTabClick = onTabClick)
            when (TrainingTab.entries[selectedTab]) {
                TrainingTab.Track -> {
                    if (!state.isLoading) {
                        TrackTab(
                            state = state,
                            onWeightChange = onWeightChange,
                            onRepsChange = onRepsChange,
                            onDistanceChange = onDistanceChange,
                            onDistanceUnitChange = onDistanceUnitChange,
                            onDurationChange = onDurationChange,
                            onSaveClick = onSaveClick,
                            onClearClick = onClearClick,
                            onUpdateClick = onUpdateClick,
                            onDeleteClick = onDeleteClick,
                            onSetClick = onSetClick,
                            onCommentClick = onCommentClick,
                            onSetCompletedChange = onSetCompletedChange,
                            onRecordClick = onRecordHistoryClick,
                            reordering = reordering,
                        )
                    }
                }

                TrainingTab.History -> {
                    historyTab { onTabClick(TrainingTab.Track.ordinal) }
                }

                TrainingTab.Graph -> {
                    graphTab()
                }
            }
        }
    }
}

@Composable
private fun TrainingTopBar(
    state: TrainingUiState,
    onBackClick: () -> Unit,
    onExercisesClick: () -> Unit,
    onRecordsClick: () -> Unit,
    onStatisticsClick: () -> Unit,
    calculators: CalculatorActions,
    onNotesClick: () -> Unit,
    onRestTimerClick: () -> Unit,
) {
    // The calculators that apply to the type: 1RM and sets for weight and reps, the plates for any weight.
    val weightAndReps = state.exerciseType == ExerciseType.WEIGHT_AND_REPS
    val applicable =
        CalculatorActions(
            onOneRepMaxClick = calculators.onOneRepMaxClick.takeIf { weightAndReps },
            onSetCalculatorClick = calculators.onSetCalculatorClick.takeIf { weightAndReps },
            onPlateCalculatorClick =
                calculators.onPlateCalculatorClick.takeIf {
                    state.exerciseType?.hasWeight == true
                },
        )
    ExerciseTopBar(
        title = state.exerciseName,
        onBackClick = onBackClick,
        notes = notesBarAction(state.hasNotesOrLink, onNotesClick),
        progress =
            if (state.isLoading) {
                null
            } else if (state.exerciseType == ExerciseType.WEIGHT_AND_REPS) {
                ProgressAction(hasRecords = true, onClick = onRecordsClick)
            } else {
                ProgressAction(hasRecords = false, onClick = onStatisticsClick)
            },
        onTitleClick = onExercisesClick,
        restTimer = restTimerBarAction(state.restTimer.timer, onRestTimerClick),
        calculators = applicable,
    )
}

@Composable
private fun TrainingTabs(
    selectedTab: Int,
    onTabClick: (Int) -> Unit,
) {
    ExerciseTabs(TrainingTab.entries.map { it.title }, selectedTab, onTabClick)
}

/** The tab row of the training screen and the exercise overview: one tab per title. */
@Composable
internal fun ExerciseTabs(
    titles: List<Int>,
    selectedTab: Int,
    onTabClick: (Int) -> Unit,
) {
    // The indicator is as wide as its tab, a line under the whole tab as in the mock-up.
    PrimaryTabRow(
        selectedTabIndex = selectedTab,
        indicator = {
            TabRowDefaults.PrimaryIndicator(
                modifier = Modifier.tabIndicatorOffset(selectedTab, matchContentSize = false),
                width = Dp.Unspecified,
                shape = RectangleShape,
            )
        },
    ) {
        titles.forEachIndexed { index, title ->
            Tab(
                selected = selectedTab == index,
                onClick = { onTabClick(index) },
                modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
                text = { Text(stringResource(title)) },
            )
        }
    }
}

@Composable
private fun TrackTab(
    state: TrainingUiState,
    onWeightChange: (Double) -> Unit,
    onRepsChange: (Double) -> Unit,
    onDistanceChange: (Double) -> Unit,
    onDistanceUnitChange: (DistanceUnit) -> Unit,
    onDurationChange: (Long) -> Unit,
    onSaveClick: () -> Unit,
    onClearClick: () -> Unit,
    onUpdateClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onSetClick: (Long) -> Unit,
    onCommentClick: (Long) -> Unit,
    onSetCompletedChange: (Long, Boolean) -> Unit,
    onRecordClick: (reps: Int) -> Unit,
    reordering: TrainingReorderActions,
) {
    val formatter = rememberColumnFormatter(state.unitSystem)
    val listState = rememberLazyListState()
    val storedIds = state.sets.map { it.set.id }
    val drag = rememberDragReorderState(listState, storedIds, reordering.onSetsReorder)
    val setsById = state.sets.associateBy { it.set.id }
    // While dragging, the rows follow the finger; the numbers stay with the places (renumbered on the drop).
    val shownSets =
        drag.shownIds(storedIds).mapIndexedNotNull { index, id -> setsById[id]?.copy(number = index + 1) }
    // Saving or updating a set closes the keyboard and takes the focus off the field that was typed in.
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val closeInput = {
        focusManager.clearFocus()
        keyboard?.hide()
    }
    // The list ends above the keyboard, so every set row stays reachable (and scrollable) while typing.
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize().imePadding()) {
        item(key = "input") {
            state.exerciseType?.let { type ->
                TypeFields(
                    type = type,
                    state = state,
                    onWeightChange = onWeightChange,
                    onRepsChange = onRepsChange,
                    onDistanceChange = onDistanceChange,
                    onDistanceUnitChange = onDistanceUnitChange,
                    onDurationChange = onDurationChange,
                    onSaveClick = {
                        closeInput()
                        onSaveClick()
                    },
                    onClearClick = onClearClick,
                    onUpdateClick = {
                        closeInput()
                        onUpdateClick()
                    },
                    onDeleteClick = onDeleteClick,
                )
            }
        }
        val type = state.exerciseType
        if (type != null && state.sets.isNotEmpty()) {
            val columns = TrackColumns(type, trackColumnWidths(type), formatter)
            itemsIndexed(shownSets, key = { _, numbered -> numbered.set.id }) { index, numbered ->
                TrackSetRow(
                    numbered = numbered,
                    columns = columns,
                    place = index to shownSets.size,
                    state = state,
                    drag = drag,
                    onSetClick = onSetClick,
                    onCommentClick = onCommentClick,
                    onSetCompletedChange = onSetCompletedChange,
                    onSetMove = reordering.onSetMove,
                    onRecordClick = onRecordClick,
                )
            }
            if (state.sets.size > 1) item(key = "hint") { SetsHint() }
        }
    }
}

/**
 * What reordering does on the training screen (LOG-07): [onSetsReorder] and [onSetMove] store a new order of the sets
 * (a drop after pressing and holding a row, a TalkBack move), and
 * [onExercisesReorder] and [onExerciseMove] the same for the day's exercises in the "Exercises" panel.
 */
data class TrainingReorderActions(
    val onSetsReorder: (setIds: List<Long>) -> Unit = {},
    val onSetMove: (setId: Long, by: Int) -> Unit = { _, _ -> },
    val onExercisesReorder: (exerciseIds: List<Long>) -> Unit = {},
    val onExerciseMove: (exerciseId: Long, by: Int) -> Unit = { _, _ -> },
    val onSupersetMove: (memberId: Long, by: Int) -> Unit = { _, _ -> },
)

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
                            NumberedSet(
                                2,
                                WorkoutSet(
                                    id = 2,
                                    exerciseId = 1,
                                    date = date,
                                    weightKg = 82.5,
                                    reps = 6,
                                    comment = "Felt easy",
                                ),
                            ),
                        ),
                ),
            onBackClick = {},
            onWeightChange = {},
            onRepsChange = {},
            onDistanceChange = {},
            onDistanceUnitChange = {},
            onDurationChange = {},
            onSaveClick = {},
            onClearClick = {},
            onUpdateClick = {},
            onDeleteClick = {},
            onDeleteConfirm = {},
            onDeleteDismiss = {},
            onSetClick = {},
            onCommentClick = {},
            onCommentChange = {},
            onCommentSave = {},
            onCommentDelete = {},
            onCommentDismiss = {},
            historyTab = {},
        )
    }
}
