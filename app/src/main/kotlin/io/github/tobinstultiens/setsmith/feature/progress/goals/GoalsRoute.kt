package io.github.tobinstultiens.setsmith.feature.progress.goals

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.navigation.LocalExercisePickResults
import io.github.tobinstultiens.setsmith.navigation.PickExerciseKey
import java.time.LocalDate

/** The request name under which the exercise picker hands the goal's exercise to this screen. */
internal const val GOAL_EXERCISE_PICK_REQUEST = "goals-exercise"

/** Everything the goals screen can ask for, so that the screen does not hold the ViewModel. */
data class GoalsActions(
    val onBack: () -> Unit,
    val onAdd: () -> Unit,
    val onGoalClick: (Long) -> Unit,
    val onChangeClick: (Long) -> Unit,
    val onDeleteClick: (Long) -> Unit,
    val onReorder: (List<Long>) -> Unit,
    val onMove: (id: Long, by: Int) -> Unit,
    val form: GoalFormActions,
    val onDismissPanel: () -> Unit,
    val onGoToDay: (LocalDate) -> Unit,
    val onConfirmDelete: () -> Unit,
    val onDismissDelete: () -> Unit,
)

/** What the add/change form can ask for. */
data class GoalFormActions(
    val onPickExercise: () -> Unit,
    val onTypeChange: (GoalType) -> Unit,
    val onTargetChange: (Double?) -> Unit,
    val onTargetSecondsChange: (Long?) -> Unit,
    val onStartChange: (LocalDate?) -> Unit,
    val onEndChange: (LocalDate?) -> Unit,
    val onSave: () -> Unit,
    val onDismiss: () -> Unit,
    val onDelete: () -> Unit = {},
) {
    companion object {
        /** Actions that do nothing, for previews. */
        val None = GoalFormActions({}, {}, {}, {}, {}, {}, {}, {})
    }
}

/**
 * Entry point of the goals screen (PRG-07): obtains the ViewModel, opens the exercise picker in pick mode for a goal's
 * exercise and takes the pick once, and opens a day on the home screen through [onGoToDay] (an ISO date).
 */
@Composable
fun GoalsRoute(
    onNavigate: (NavKey) -> Unit,
    onGoToDay: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: GoalsViewModel =
        hiltViewModel<GoalsViewModel, GoalsViewModel.Factory>(creationCallback = { it.create(null) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val picks = LocalExercisePickResults.current
    val picked = picks.peek(GOAL_EXERCISE_PICK_REQUEST)
    LaunchedEffect(picked) {
        if (picked != null) {
            viewModel.onExercisePicked(picked)
            picks.consume(GOAL_EXERCISE_PICK_REQUEST)
        }
    }
    val pickExercise = { onNavigate(PickExerciseKey(pickRequest = GOAL_EXERCISE_PICK_REQUEST)) }
    GoalsScreen(
        state = state,
        actions = goalsActions(viewModel, onBack, onAdd = pickExercise, onPickExercise = pickExercise, onGoToDay),
    )
}

/** The actions of [viewModel]'s goals, for the goals screen and for an exercise's goals tab. */
fun goalsActions(
    viewModel: GoalsViewModel,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onPickExercise: () -> Unit,
    onGoToDay: (String) -> Unit,
) = GoalsActions(
    onBack = onBack,
    onAdd = onAdd,
    onGoalClick = viewModel::onGoalClick,
    onChangeClick = viewModel::onChangeClick,
    onDeleteClick = viewModel::onDeleteClick,
    onReorder = viewModel::onReorder,
    onMove = viewModel::onMove,
    form =
        GoalFormActions(
            onPickExercise = onPickExercise,
            onTypeChange = viewModel::onTypeChange,
            onTargetChange = viewModel::onTargetChange,
            onTargetSecondsChange = viewModel::onTargetSecondsChange,
            onStartChange = viewModel::onStartChange,
            onEndChange = viewModel::onEndChange,
            onSave = viewModel::onSave,
            onDismiss = viewModel::onDismissForm,
            onDelete = viewModel::onDeleteFromForm,
        ),
    onDismissPanel = viewModel::onDismissPanel,
    onGoToDay = { onGoToDay(it.toString()) },
    onConfirmDelete = viewModel::onConfirmDelete,
    onDismissDelete = viewModel::onDismissDelete,
)
