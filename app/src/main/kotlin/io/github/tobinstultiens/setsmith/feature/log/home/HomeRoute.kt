package io.github.tobinstultiens.setsmith.feature.log.home

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.navigation.AddExerciseKey
import io.github.tobinstultiens.setsmith.navigation.AnalysisKey
import io.github.tobinstultiens.setsmith.navigation.BodyTrackerKey
import io.github.tobinstultiens.setsmith.navigation.CalendarKey
import io.github.tobinstultiens.setsmith.navigation.CopyWorkoutKey
import io.github.tobinstultiens.setsmith.navigation.GoalsKey
import io.github.tobinstultiens.setsmith.navigation.HomeKey
import io.github.tobinstultiens.setsmith.navigation.LocalDatePickResults
import io.github.tobinstultiens.setsmith.navigation.LocalExercisePickResults
import io.github.tobinstultiens.setsmith.navigation.PickExerciseKey
import io.github.tobinstultiens.setsmith.navigation.RoutinesKey
import io.github.tobinstultiens.setsmith.navigation.SettingsKey
import io.github.tobinstultiens.setsmith.navigation.ToolsKey
import io.github.tobinstultiens.setsmith.navigation.TrainingKey

/** The request name under which the exercise picker returns the exercise that replaces a selected one. */
internal const val REPLACE_EXERCISE_REQUEST = "home-replace-exercise"

/** The request names under which the calendar returns the day to copy from and the day to move to (LOG-08). */
internal const val COPY_SOURCE_REQUEST = "home-copy-source"
internal const val MOVE_TARGET_REQUEST = "home-move-target"

/**
 * Entry point of the home feature: obtains the ViewModel for [key] and turns taps into navigation keys. The key may
 * carry the day to open on (the calendar's "Go to day"); the ViewModel starts on it. "Replace" in selection mode
 * opens the exercise picker limited to the selected exercise's type, and the exercise chosen there replaces it.
 * "Copy workout" and "Move workout" open the calendar to pick a day, which goes to the ViewModel; the copy screen
 * opens when the state asks for it, and a workout to share is turned into text here and handed to the system share
 * sheet (LOG-08).
 */
@Composable
fun HomeRoute(
    onNavigate: (NavKey) -> Unit,
    key: HomeKey = HomeKey(),
    viewModel: HomeViewModel =
        hiltViewModel<HomeViewModel, HomeViewModel.Factory>(creationCallback = { factory -> factory.create(key) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // A screen left open overnight must not keep calling the old day "Today".
    LifecycleEventEffect(Lifecycle.Event.ON_START, onEvent = viewModel::onScreenStarted)
    val pickResults = LocalExercisePickResults.current
    val replacement = pickResults.peek(REPLACE_EXERCISE_REQUEST)
    LaunchedEffect(replacement) {
        if (replacement != null) {
            viewModel.onReplacementPicked(replacement)
            pickResults.consume(REPLACE_EXERCISE_REQUEST)
        }
    }
    WorkoutTransferEffects(state, viewModel, onNavigate)
    val activity = LocalActivity.current
    // Registered before the screen's own handlers, so closing selection mode comes first.
    ConfirmExitHandler(enabled = state.confirmBeforeExit, onExit = { activity?.finish() })
    HomeScreen(
        state = state,
        onPreviousDayClick = viewModel::onPreviousDay,
        onNextDayClick = viewModel::onNextDay,
        onTodayClick = viewModel::onTodayClick,
        onCalendarClick = { onNavigate(CalendarKey()) },
        onAddExerciseClick = { onNavigate(AddExerciseKey(state.date.toString())) },
        onExerciseClick = { exerciseId -> onNavigate(TrainingKey(exerciseId, state.date.toString())) },
        onMenuItemClick = { item ->
            onNavigate(
                when (item) {
                    HomeMenuItem.Routines -> RoutinesKey(state.date.toString())
                    HomeMenuItem.BodyTracker -> BodyTrackerKey
                    HomeMenuItem.Analysis -> AnalysisKey
                    HomeMenuItem.Goals -> GoalsKey
                    HomeMenuItem.Tools -> ToolsKey
                    HomeMenuItem.Settings -> SettingsKey
                },
            )
        },
        onCommentWorkoutClick = viewModel::onCommentWorkoutClick,
        onCommentChange = viewModel::onCommentChange,
        onCommentSave = viewModel::onCommentSave,
        onCommentDelete = viewModel::onCommentDelete,
        onCommentDismiss = viewModel::onCommentDismiss,
        selection = selectionActions(state, viewModel, onNavigate),
        transfer = transferActions(state, viewModel, onNavigate),
        supersets = supersetActions(viewModel.supersets),
        timer = timerActions(viewModel),
    )
    TimerPermissionRequest(state.timer?.permission, viewModel.timer.permission::onRequestShown)
}

/** The workout timer (LOG-10) goes to the timer part of the ViewModel. */
private fun timerActions(viewModel: HomeViewModel): HomeTimerActions {
    val timer = viewModel.timer
    return HomeTimerActions(
        onStart = timer.questions::onStartClick,
        onStop = timer::onStopClick,
        onEntryOpen = { timer.entry.onOpen() },
        onResume = timer.questions::onResumeClick,
        onRestart = timer.questions::onRestartClick,
        onClear = timer.questions::onClearClick,
        onAutoStartChange = timer::onAutoStartChange,
        onAutoStopChange = timer::onAutoStopChange,
        onShowDay = viewModel::selectDate,
        onGoToToday = viewModel::onTodayClick,
        onTodayNoticeDismiss = timer::onTodayNoticeDismiss,
        entry =
            HomeTimerEntryActions(
                onStartChange = timer.entry::onStartChange,
                onEndChange = timer.entry::onEndChange,
                onSave = timer.entry::onSave,
                onClear = timer.entry::onClear,
                onDismiss = timer.entry::onDismiss,
            ),
        onQuestionConfirm = timer.questions::onConfirm,
        onQuestionDismiss = timer.questions::onDismiss,
        onEnterOtherEnd = timer.questions::onEnterOtherEnd,
        onPermissionContinue = timer.permission::onContinue,
        onPermissionNotNow = timer.permission::onNotNow,
        onMessageShown = timer::onMessageShown,
    )
}

/**
 * Shows the system's question for the notification permission when the state asks for it (after the reason, once,
 * Android 13 and later), then reports it shown. The answer needs nothing here: the notification follows the
 * permission when the app comes back to the front.
 */
@Composable
private fun TimerPermissionRequest(
    step: TimerPermissionStep?,
    onShown: () -> Unit,
) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(step) {
        if (step == TimerPermissionStep.REQUEST) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            currentOnShown()
        }
    }
}

/** The superset dialogs (LOG-11) go to the superset part of the ViewModel. */
private fun supersetActions(supersets: HomeSupersets) =
    HomeSupersetActions(
        onCreateNameChange = supersets.creation::onNameChange,
        onCreateColorChange = supersets.creation::onColorChange,
        onCreateConfirm = supersets.creation::onConfirm,
        onCreateDismiss = supersets.creation::onDismiss,
        onEdit = supersets.editor::onOpen,
        onEditorNameChange = supersets.editor::onNameChange,
        onEditorColorChange = supersets.editor::onColorChange,
        onEditorJumpChange = supersets.editor::onJumpChange,
        onEditorRestAfterRoundChange = supersets.editor::onRestAfterRoundChange,
        onEditorSave = supersets.editor::onSave,
        onEditorRemove = supersets.editor::onRemove,
        onEditorDissolve = supersets.editor::onDissolve,
        onEditorDismiss = supersets.editor::onDismiss,
        onCopyClick = supersets.copy::onOpen,
        onCopyPick = { supersets.copy.onPick(it.superset) },
        onCopyDismiss = supersets.copy::onDismiss,
        onMessageShown = supersets::onMessageShown,
    )

/** Selection mode (LOG-07, LOG-11): Replace opens the picker the state allows; the rest goes to the ViewModel. */
private fun selectionActions(
    state: HomeUiState,
    viewModel: HomeViewModel,
    onNavigate: (NavKey) -> Unit,
) = HomeSelectionActions(
    onLongClick = viewModel::onExerciseLongClick,
    onToggle = viewModel::onExerciseSelectionToggle,
    onClose = viewModel::onCloseSelection,
    onReorderClick = viewModel::onReorderClick,
    onReorderDone = viewModel::onReorderDone,
    onExercisesReorder = viewModel::onExercisesReorder,
    onExerciseMove = viewModel::onExerciseMove,
    onReplaceClick = { exerciseId ->
        // The picker offers what the state says may replace the exercise; the rule is in the domain.
        state.selection?.replacement?.let { candidates ->
            viewModel.onReplaceStarted(exerciseId)
            onNavigate(PickExerciseKey.limitedTo(REPLACE_EXERCISE_REQUEST, candidates))
        }
    },
    onDeleteClick = viewModel::onDeleteClick,
    onDeleteConfirm = viewModel::onDeleteConfirm,
    onDeleteDismiss = viewModel::onDeleteDismiss,
    onSupersetClick = viewModel::onSupersetClick,
    onSupersetMove = viewModel::onSupersetMove,
)

/** Copy and move open the calendar to pick a day; the rest goes to the ViewModel. */
private fun transferActions(
    state: HomeUiState,
    viewModel: HomeViewModel,
    onNavigate: (NavKey) -> Unit,
) = HomeTransferActions(
    onCopyWorkoutClick = {
        onNavigate(CalendarKey(pickRequest = COPY_SOURCE_REQUEST, date = state.date.toString()))
    },
    onCopyPreviousClick = viewModel::onCopyPreviousClick,
    onMoveWorkoutClick = {
        onNavigate(CalendarKey(pickRequest = MOVE_TARGET_REQUEST, date = state.date.toString()))
    },
    onShareWorkoutClick = viewModel::onShareClick,
    onMessageShown = viewModel::onTransferMessageShown,
    onMoveConfirm = viewModel::onMoveConfirm,
    onMoveDismiss = viewModel::onMoveDismiss,
    onShareOptionsChange = viewModel::onShareOptionsChange,
    onShareConfirm = viewModel::onShareConfirm,
    onShareDismiss = viewModel::onShareDismiss,
)

/**
 * Takes the days picked in the calendar to copy from and move to, opens the copy screen when the state asks for it,
 * and hands a workout to share to the system share sheet as plain text, then tells the ViewModel it was handed over.
 */
@Composable
private fun WorkoutTransferEffects(
    state: HomeUiState,
    viewModel: HomeViewModel,
    onNavigate: (NavKey) -> Unit,
) {
    val datePicks = LocalDatePickResults.current
    val copySource = datePicks.peek(COPY_SOURCE_REQUEST)
    LaunchedEffect(copySource) {
        if (copySource != null) {
            viewModel.onCopySourcePicked(copySource)
            datePicks.consume(COPY_SOURCE_REQUEST)
        }
    }
    val moveTarget = datePicks.peek(MOVE_TARGET_REQUEST)
    LaunchedEffect(moveTarget) {
        if (moveTarget != null) {
            viewModel.onMoveTargetPicked(moveTarget)
            datePicks.consume(MOVE_TARGET_REQUEST)
        }
    }
    LaunchedEffect(state.transfer.copySource) {
        state.transfer.copySource?.let { source ->
            viewModel.onCopyScreenOpened()
            onNavigate(CopyWorkoutKey(sourceDate = source.toString(), targetDate = state.date.toString()))
        }
    }
    val context = LocalContext.current
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    val title = stringResource(R.string.share_title)
    LaunchedEffect(state.transfer.shareRequest) {
        state.transfer.shareRequest?.let { share ->
            val text = WorkoutShareText(workoutShareLabels(resources), locale).format(share)
            viewModel.onShareRequestShown()
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
            try {
                context.startActivity(Intent.createChooser(send, title))
            } catch (_: ActivityNotFoundException) {
                // No app to share with: nothing opens and the screen stays as it is.
            }
        }
    }
}
