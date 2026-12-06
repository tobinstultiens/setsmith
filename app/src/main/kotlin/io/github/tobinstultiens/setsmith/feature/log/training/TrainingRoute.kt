package io.github.tobinstultiens.setsmith.feature.log.training

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseLink
import io.github.tobinstultiens.setsmith.navigation.AddExerciseKey
import io.github.tobinstultiens.setsmith.navigation.HomeKey
import io.github.tobinstultiens.setsmith.navigation.OneRepMaxCalculatorKey
import io.github.tobinstultiens.setsmith.navigation.PlateCalculatorKey
import io.github.tobinstultiens.setsmith.navigation.ProgressKey
import io.github.tobinstultiens.setsmith.navigation.SetCalculatorKey
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import io.github.tobinstultiens.setsmith.shared.RecordHistorySheet
import io.github.tobinstultiens.setsmith.shared.RecordHistoryViewModel

/**
 * Entry point of the training feature: obtains the ViewModel for [key] and connects it to the screen.
 * [onNavigate] opens another key (a set of another day, from the history). [historyViewModel] and [graphViewModel] are only called when
 * their tab is shown.
 * Another exercise of the same day (from the exercise list, the "next exercise" question or a superset jump) is opened
 * through [onNavigate] too; the navigation replaces this screen with it rather than stacking it.
 * The trophy of a record set, on the Track list and in the History tab, opens the record history of its rep count
 * ([recordHistoryViewModel]); its "Go to day" opens the home screen on that day, as [HomeKey] through [onNavigate].
 */
@Composable
fun TrainingRoute(
    key: TrainingKey,
    onBack: () -> Unit,
    onNavigate: (NavKey) -> Unit,
    viewModel: TrainingViewModel =
        hiltViewModel<TrainingViewModel, TrainingViewModel.Factory>(
            creationCallback = { factory -> factory.create(key) },
        ),
    historyViewModel: @Composable () -> HistoryViewModel = { hiltHistoryViewModel(key) },
    graphViewModel: @Composable () -> GraphViewModel = { hiltGraphViewModel(key) },
    recordHistoryViewModel: @Composable () -> RecordHistoryViewModel = { hiltRecordHistoryViewModel(key.exerciseId) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val recordHistory = recordHistoryViewModel()
    val recordHistoryState by recordHistory.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    SupersetJumpEffect(state.jump, key, viewModel::onJumpDone, onNavigate)
    KeepScreenOn(state.keepScreenOn)
    TrainingScreen(
        state = state,
        onBackClick = onBack,
        onWeightChange = viewModel::onWeightChange,
        onRepsChange = viewModel::onRepsChange,
        onDistanceChange = viewModel::onDistanceChange,
        onDistanceUnitChange = viewModel::onDistanceUnitChange,
        onDurationChange = viewModel::onDurationChange,
        onEffortSelect = viewModel::onEffortSelect,
        onSaveClick = viewModel::onSaveClick,
        onClearClick = viewModel::onClearClick,
        onUpdateClick = viewModel::onUpdateClick,
        onDeleteClick = viewModel::onDeleteClick,
        onDeleteConfirm = viewModel::onDeleteConfirm,
        onDeleteDismiss = viewModel::onDeleteDismiss,
        onSetClick = viewModel::onSetClick,
        onCommentClick = viewModel::onCommentClick,
        onCommentChange = viewModel::onCommentChange,
        onCommentSave = viewModel::onCommentSave,
        onCommentDelete = viewModel::onCommentDelete,
        onCommentDismiss = viewModel::onCommentDismiss,
        onRecordNoticeShown = viewModel::onRecordNoticeShown,
        onRecordHistoryClick = recordHistory::onOpen,
        onProgressClick = { onNavigate(ProgressKey(key.exerciseId, key.date)) },
        onOneRepMaxClick = { onNavigate(OneRepMaxCalculatorKey(key.exerciseId, key.date, state.selectedSetId)) },
        onSetCalculatorClick = { onNavigate(SetCalculatorKey(key.exerciseId, key.date)) },
        // The weight in the Track tab's field, in the exercise's unit, is the calculator's target.
        onPlateCalculatorClick = { onNavigate(PlateCalculatorKey(key.exerciseId, state.weight)) },
        historyTab = { showTrack ->
            HistoryTabSlot(key, historyViewModel(), viewModel, onNavigate, showTrack, recordHistory::onOpen)
        },
        graphTab = { GraphTabSlot(graphViewModel(), onNavigate) },
        onSetCompletedChange = viewModel::onSetCompletedChange,
        onExerciseClick = { exerciseId -> onNavigate(TrainingKey(exerciseId, key.date)) },
        onNextExerciseGo = { exerciseId ->
            viewModel.onNextExerciseAnswered()
            onNavigate(TrainingKey(exerciseId, key.date))
        },
        onNextExerciseStay = viewModel::onNextExerciseAnswered,
        reordering = reorderActions(viewModel),
        notes = notesActions(viewModel, onOpenLink = { link -> openLink(context, link) }),
        restTimer = restTimerActions(viewModel.restTimer),
        exerciseList = exerciseListActions(key, onNavigate),
        drops =
            TrainingDropActions(
                onDropClick = viewModel::onDropClick,
                onDismiss = viewModel::onDropDismiss,
                onStepSelect = viewModel::onDropStepSelect,
                onNotADrop = viewModel::onNotADropClick,
            ),
    )
    RestTimerPermissionRequest(state.restTimer.permission, viewModel.restTimer.permission::onRequestShown)
    RecordHistorySheet(
        state = recordHistoryState,
        onGoToDay = { date -> onNavigate(HomeKey(date = date.toString())) },
        onDismiss = recordHistory::onDismiss,
    )
}

/**
 * The three actions of the exercise list (GAP-03): "Add exercise" opens the picker for the day (the chosen exercise
 * opens on top, as from the home screen); "Add to superset" opens the home screen on the day with the current exercise
 * selected, where the superset flow of the selection mode takes over; "Home" opens the home screen on the day, which
 * leaves one home screen on the back stack ([HomeKey] with a date is "Go to day").
 */
private fun exerciseListActions(
    key: TrainingKey,
    onNavigate: (NavKey) -> Unit,
) = DayExerciseActions(
    onAddExercise = { onNavigate(AddExerciseKey(key.date)) },
    onAddToSuperset = { onNavigate(HomeKey(date = key.date, selectExerciseId = key.exerciseId)) },
    onHome = { onNavigate(HomeKey(date = key.date)) },
)

/** Reordering sets and exercises (LOG-07). */
private fun reorderActions(viewModel: TrainingViewModel) =
    TrainingReorderActions(
        onSetsReorder = viewModel::onSetsReorder,
        onSetMove = viewModel::onSetMove,
        onExercisesReorder = viewModel::onExercisesReorder,
        onExerciseMove = viewModel::onExerciseMove,
        onSupersetMove = viewModel::onSupersetMove,
    )

/** The rest timer's action, panel and permission question (TLS-01) go to the rest timer part of the ViewModel. */
private fun restTimerActions(timer: TrainingRestTimer) =
    RestTimerActions(
        onOpen = timer::open,
        onClose = timer::close,
        onDurationChange = timer::onDurationChange,
        onStart = timer::start,
        onPause = timer::pause,
        onResume = timer::resume,
        onReset = timer::reset,
        onOptionsChange = timer::onOptionsChange,
        onPermissionContinue = timer.permission::onContinue,
        onPermissionNotNow = timer.permission::onNotNow,
    )

/**
 * Shows the system's question for the notification permission when the state asks for it (after the reason, once,
 * Android 13 and later), then reports it shown. The answer needs nothing here: the rest timer works the same either
 * way, and its notification shows as soon as the permission is there.
 */
@Composable
private fun RestTimerPermissionRequest(
    step: RestTimerPermissionStep?,
    onShown: () -> Unit,
) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(step) {
        if (step == RestTimerPermissionStep.REQUEST) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            currentOnShown()
        }
    }
}

/**
 * "Jump between exercises" (LOG-11): after a new set of a superset member the next member is shown, once per save
 * ([onJumpDone] clears the jump first); [onNavigate] replaces this screen with it (see `trainingNavigation`), so Back
 * still leaves training in one step. A record set just before goes along, so its notice is shown there.
 */
@Composable
private fun SupersetJumpEffect(
    jump: SupersetJumpUi?,
    key: TrainingKey,
    onJumpDone: () -> Unit,
    onNavigate: (NavKey) -> Unit,
) {
    LaunchedEffect(jump) {
        if (jump != null) {
            onJumpDone()
            onNavigate(
                TrainingKey(
                    exerciseId = jump.exerciseId,
                    date = key.date,
                    recordNoticeExerciseId = key.exerciseId.takeIf { jump.carriesRecordNotice },
                ),
            )
        }
    }
}

/** The notes action and panel of [viewModel]; [onOpenLink] is the Route's, as opening a link is not the ViewModel's. */
private fun notesActions(
    viewModel: TrainingViewModel,
    onOpenLink: (String) -> Boolean,
) = TrainingNotesActions(
    onOpen = viewModel::onNotesOpen,
    onClose = viewModel::onNotesClose,
    onEdit = viewModel::onNotesEdit,
    onNotesChange = viewModel::onNotesDraftChange,
    onLinkChange = viewModel::onLinkDraftChange,
    onSave = viewModel::onNotesSave,
    onOpenLink = onOpenLink,
)

/**
 * Asks the system to show [link] in the browser or the app that handles it (EXR-03). Returns false when nothing on
 * the device can open it, so the screen can say so instead of crashing. Nothing is fetched by the app itself.
 *
 * Only a link that [ExerciseLink.canOpen] accepts is handed to the system; for any other text (a `javascript:`,
 * `intent:`, `content:` or `file:` address from a restored backup) nothing is started and false is returned. The
 * panel does not offer to open such a link at all; this check is the last line, so no stored text reaches the system.
 *
 * Android matches the scheme and host of an app's link filter case-sensitively, so the link is normalised here as
 * well as when it is stored: a link that reached the database another way (a restored backup) still opens.
 */
internal fun openLink(
    context: Context,
    link: String,
): Boolean {
    if (!ExerciseLink.canOpen(link)) return false
    return try {
        val uri = ExerciseLink.normalize(link).toUri().normalizeScheme()
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE))
        true
    } catch (_: ActivityNotFoundException) {
        // Nothing on the device handles the address.
        false
    } catch (_: RuntimeException) {
        // Whatever else starting an activity throws: the handling app does not let others start it
        // (SecurityException), a `file:` address (FileUriExposedException), or the system refusing the request
        // ("Failure from system", for example a link too long to pass to it).
        false
    }
}

/**
 * Keeps the display awake while this screen is shown and the setting is on ("Keep screen on", SET-01), and stops
 * doing so as soon as the setting is turned off or the screen is left, so no other screen is kept awake.
 */
@Composable
internal fun KeepScreenOn(keep: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, keep) {
        view.keepScreenOn = keep
        onDispose { view.keepScreenOn = false }
    }
}
