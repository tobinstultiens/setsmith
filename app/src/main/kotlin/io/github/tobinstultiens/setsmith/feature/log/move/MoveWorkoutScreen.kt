package io.github.tobinstultiens.setsmith.feature.log.move

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.MoveReviewNote
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTicks
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.OneLineTopBar
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.TickExerciseUi
import io.github.tobinstultiens.setsmith.shared.TickListActions
import io.github.tobinstultiens.setsmith.shared.TickListBottomBar
import io.github.tobinstultiens.setsmith.shared.TickSetUi
import io.github.tobinstultiens.setsmith.shared.WorkoutTickList
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The review of "Move workout" (GAP-02): the day's exercises and sets, all ticked at first, in the tick list that
 * "Copy workout" and "Share workout" use too, under a line that says what moves. "Choose date" in the bottom bar opens
 * the date choice; it is disabled, and says why, while nothing is ticked.
 */
@Composable
fun MoveWorkoutScreen(
    state: MoveWorkoutUiState,
    actions: MoveWorkoutActions,
    modifier: Modifier = Modifier,
) {
    val nothingTicked = stringResource(R.string.move_nothing_ticked)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            OneLineTopBar(
                title = stringResource(R.string.move_review_title),
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
        bottomBar = {
            if (!state.isDayEmpty) {
                TickListBottomBar(
                    text = stringResource(R.string.move_choose_date),
                    onClick = actions.onChooseDateClick,
                    enabled = state.canChooseDate,
                    disabledReason = nothingTicked.takeIf { !state.isLoading },
                )
            }
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (state.isDayEmpty) {
                val locale = LocalConfiguration.current.locales[0]
                val day = state.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
                Text(
                    text = stringResource(R.string.move_review_empty, day),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(Spacing.Lg),
                )
            } else if (!state.isLoading) {
                MoveList(state, actions)
            }
        }
    }
}

@Composable
private fun MoveList(
    state: MoveWorkoutUiState,
    actions: MoveWorkoutActions,
) {
    val resources = LocalResources.current
    val tickActions =
        remember(actions, resources) {
            TickListActions(
                onSetTickChange = actions.onSetTickChange,
                onExerciseTickToggle = actions.onExerciseTickToggle,
                setDescription = { resources.getString(R.string.move_tick_set, it) },
                exerciseDescription = { resources.getString(R.string.move_tick_exercise, it) },
            )
        }
    WorkoutTickList(state.exercises, tickActions, showEffort = state.showEffort) {
        Column(modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)) {
            Text(
                text = stringResource(R.string.move_review_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.note?.let { note ->
                Text(
                    text = stringResource(note.text()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.Xs),
                )
            }
        }
    }
}

@StringRes
private fun MoveReviewNote.text(): Int =
    when (this) {
        MoveReviewNote.WHOLE_COMMENT_AND_TIME -> R.string.move_review_whole_comment_and_time
        MoveReviewNote.WHOLE_COMMENT -> R.string.move_review_whole_comment
        MoveReviewNote.WHOLE_TIME -> R.string.move_review_whole_time
        MoveReviewNote.PART_COMMENT_AND_TIME -> R.string.move_review_part_comment_and_time
        MoveReviewNote.PART_COMMENT -> R.string.move_review_part_comment
        MoveReviewNote.PART_TIME -> R.string.move_review_part_time
        MoveReviewNote.PART_ONLY_SETS -> R.string.move_review_part_only_sets
    }

@PreviewLightDark
@Composable
private fun MoveWorkoutScreenPreview() {
    val day = LocalDate.of(2026, 12, 2)

    fun set(
        id: Long,
        weightKg: Double,
    ) = WorkoutSet(id = id, exerciseId = 1, date = day, weightKg = weightKg, reps = 5)
    SetsmithTheme {
        MoveWorkoutScreen(
            state =
                MoveWorkoutUiState(
                    date = day,
                    isLoading = false,
                    ticks = WorkoutTicks.of(listOf(set(1, 100.0), set(2, 102.5)), unticked = setOf(2)),
                    exercises =
                        listOf(
                            TickExerciseUi(
                                exerciseId = 1,
                                name = "Bench Press",
                                type = ExerciseType.WEIGHT_AND_REPS,
                                weightUnits = UnitSystem.METRIC,
                                sets =
                                    listOf(
                                        TickSetUi(1, 1, set(1, 100.0), isTicked = true),
                                        TickSetUi(2, 2, set(2, 102.5), isTicked = false),
                                    ),
                            ),
                        ),
                ),
            actions = MoveWorkoutActions(),
        )
    }
}
