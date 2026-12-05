package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCount
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.shared.WorkoutExerciseOrderItem
import io.github.tobinstultiens.setsmith.shared.WorkoutExerciseOrderList

/**
 * The navigation panel (a bottom sheet): the day's exercises in workout order, the current one marked with a check,
 * each with its set count (completed of total while "Mark sets complete" is on, else the number of sets), then
 * the three [DayExerciseActions]. Tapping one calls [onExerciseClick]; dragging one by its
 * handle (or TalkBack's "Move up" and "Move down") changes the day's order (LOG-07), which the home screen, the
 * calendar and the export follow. A superset (LOG-11) is one block with its name and bar; it moves as a whole, and its
 * members only within it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DayExercisesSheet(
    state: TrainingUiState,
    onDismiss: () -> Unit,
    onExerciseClick: (exerciseId: Long) -> Unit,
    reordering: TrainingReorderActions = TrainingReorderActions(),
    actions: DayExerciseActions = DayExerciseActions(),
) {
    // Fully expanded at once (as high as its content, up to the screen): the actions must not start below the fold.
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        SectionHeader(stringResource(R.string.training_exercises_title))
        WorkoutExerciseOrderList(
            exercises =
                state.dayExercises.map {
                    WorkoutExerciseOrderItem(
                        exerciseId = it.exerciseId,
                        name = it.name,
                        count = SetCount.of(it.progress, state.markSetsComplete),
                        isCurrent = it.isCurrent,
                        canMove = it.canMove,
                        superset = it.superset,
                    )
                },
            onReorder = reordering.onExercisesReorder,
            onMove = reordering.onExerciseMove,
            onMoveSuperset = reordering.onSupersetMove,
            onClick = onExerciseClick,
            modifier = Modifier.weight(1f, fill = false),
        )
        // Outside the scrolling list, so the actions stay in view however many exercises the day has.
        DayExerciseActionRows(
            canAddToSuperset = state.dayExercises.any { it.isCurrent && it.canMove },
            actions =
                DayExerciseActions(
                    onAddExercise = { dismissThen(onDismiss, actions.onAddExercise) },
                    onAddToSuperset = { dismissThen(onDismiss, actions.onAddToSuperset) },
                    onHome = { dismissThen(onDismiss, actions.onHome) },
                ),
        )
    }
}

private fun dismissThen(
    onDismiss: () -> Unit,
    action: () -> Unit,
) {
    onDismiss()
    action()
}

/** The question whether to go to the next exercise with incomplete sets; dismissing the dialog counts as "Stay". */
@Composable
internal fun NextExerciseDialog(
    question: NextExerciseQuestionUi,
    onGo: (exerciseId: Long) -> Unit,
    onStay: () -> Unit,
) {
    ConfirmationDialog(
        title = stringResource(R.string.training_next_exercise_title),
        message = stringResource(R.string.training_next_exercise_message, question.name),
        confirmLabel = stringResource(R.string.training_next_exercise_go),
        dismissLabel = stringResource(R.string.training_next_exercise_stay),
        onConfirm = { onGo(question.exerciseId) },
        onDismiss = onStay,
    )
}

@PreviewLightDark
@Composable
private fun DayExercisesSheetPreview() {
    SetsmithTheme {
        DayExercisesSheet(
            state =
                TrainingUiState(
                    markSetsComplete = true,
                    dayExercises =
                        listOf(
                            DayExerciseUi(1, "Barbell Bench Press", CompletionProgress(2, 3), isCurrent = true),
                            DayExerciseUi(2, "Barbell Squat", CompletionProgress(0, 3), isCurrent = false),
                        ),
                ),
            onDismiss = {},
            onExerciseClick = {},
        )
    }
}
