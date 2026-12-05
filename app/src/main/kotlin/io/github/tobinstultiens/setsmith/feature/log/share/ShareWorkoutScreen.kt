package io.github.tobinstultiens.setsmith.feature.log.share

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import io.github.tobinstultiens.setsmith.core.ui.component.OneLineTopBar
import io.github.tobinstultiens.setsmith.core.ui.component.TopBarAction
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.TickExerciseUi
import io.github.tobinstultiens.setsmith.shared.TickListActions
import io.github.tobinstultiens.setsmith.shared.TickSetUi
import io.github.tobinstultiens.setsmith.shared.WorkoutTickList
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The share review (GAP-01): the day's exercises and sets, all ticked at first, in the tick list that "Copy workout"
 * uses too, above the two share options. "Share" in the top bar hands the ticked sets to the share sheet; it is
 * disabled, and says why, while nothing is ticked.
 */
@Composable
fun ShareWorkoutScreen(
    state: ShareWorkoutUiState,
    actions: ShareWorkoutActions,
    modifier: Modifier = Modifier,
) {
    val nothingTicked = stringResource(R.string.share_nothing_ticked)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            OneLineTopBar(
                title = stringResource(R.string.share_title),
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions =
                    listOf(
                        TopBarAction(
                            icon = SetsmithIcons.Check,
                            description = stringResource(R.string.share_confirm),
                            text = stringResource(R.string.share_confirm),
                            enabled = state.canShare,
                            stateDescription = nothingTicked.takeIf { !state.canShare && !state.isLoading },
                            onClick = actions.onShareClick,
                        ),
                    ),
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (state.isDayEmpty) {
                val locale = LocalConfiguration.current.locales[0]
                val day = state.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
                Text(
                    text = stringResource(R.string.share_empty, day),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(Spacing.Lg),
                )
            } else if (!state.isLoading) {
                ShareList(state, actions)
            }
        }
    }
}

@Composable
private fun ShareList(
    state: ShareWorkoutUiState,
    actions: ShareWorkoutActions,
) {
    val resources = LocalResources.current
    val tickActions =
        remember(actions, resources) {
            TickListActions(
                onSetTickChange = actions.onSetTickChange,
                onExerciseTickToggle = actions.onExerciseTickToggle,
                setDescription = { resources.getString(R.string.share_tick_set, it) },
                exerciseDescription = { resources.getString(R.string.share_tick_exercise, it) },
            )
        }
    WorkoutTickList(state.exercises, tickActions) {
        Column {
            Text(
                text = stringResource(R.string.share_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
            )
            val options = state.options
            OptionRow(stringResource(R.string.share_include_volume), options.includeVolume) {
                actions.onOptionsChange(options.copy(includeVolume = it))
            }
            OptionRow(stringResource(R.string.share_include_set_counts), options.includeSetCounts) {
                actions.onOptionsChange(options.copy(includeSetCounts = it))
            }
        }
    }
}

/** A check box with its label; the whole row toggles it. */
@Composable
private fun OptionRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Md)
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label, modifier = Modifier.padding(start = Spacing.Md))
    }
}

@PreviewLightDark
@Composable
private fun ShareWorkoutScreenPreview() {
    val day = LocalDate.of(2026, 12, 2)

    fun set(
        id: Long,
        weightKg: Double,
    ) = WorkoutSet(id = id, exerciseId = 1, date = day, weightKg = weightKg, reps = 5)
    SetsmithTheme {
        ShareWorkoutScreen(
            state =
                ShareWorkoutUiState(
                    date = day,
                    isLoading = false,
                    options = WorkoutShareOptions(includeVolume = true),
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
            actions = ShareWorkoutActions(),
        )
    }
}
