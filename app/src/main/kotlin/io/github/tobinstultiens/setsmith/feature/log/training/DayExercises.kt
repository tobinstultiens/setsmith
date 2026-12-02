package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.ProgressCount

/**
 * The navigation panel (a bottom sheet): the day's exercises in workout order, the current one marked, each with its
 * completed and total sets while "Mark sets complete" is on. Tapping one calls [onExerciseClick].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DayExercisesSheet(
    state: TrainingUiState,
    onDismiss: () -> Unit,
    onExerciseClick: (exerciseId: Long) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        SectionHeader(stringResource(R.string.training_exercises_title))
        LazyColumn {
            items(state.dayExercises, key = { it.exerciseId }) { exercise ->
                DayExerciseRow(
                    exercise = exercise,
                    showProgress = state.markSetsComplete,
                    onClick = { onExerciseClick(exercise.exerciseId) },
                )
            }
        }
    }
}

@Composable
private fun DayExerciseRow(
    exercise: DayExerciseUi,
    showProgress: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val currentDescription = stringResource(R.string.training_exercises_current)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(if (exercise.isCurrent) colors.primaryContainer else colors.surface)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)
                .semantics {
                    selected = exercise.isCurrent
                    if (exercise.isCurrent) stateDescription = currentDescription
                },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Text(text = exercise.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (showProgress) ProgressCount(exercise.progress)
    }
    HorizontalDivider(color = colors.outlineVariant)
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
