package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.ui.component.SiblingTabs
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

private fun OverviewTab.title(): Int =
    when (this) {
        OverviewTab.History -> R.string.training_tab_history
        OverviewTab.Graph -> R.string.training_tab_graph
    }

/**
 * The exercise overview: one exercise outside a workout, with the same History and Graph tabs as the training screen
 * ([historyTab] and [graphTab] are those tabs' content), and the training screen's one-line top bar without its rest
 * timer, exercise list and calculators: back, the exercise's name (not a button), the trophy (its records, or its
 * statistics when the type has no records) and its notes and link. There is no Track tab and no way to log a set.
 */
@Composable
fun ExerciseOverviewScreen(
    state: ExerciseOverviewUiState,
    actions: ExerciseOverviewActions,
    historyTab: @Composable () -> Unit,
    graphTab: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            ExerciseTopBar(
                title = state.exerciseName,
                onBackClick = actions.onBackClick,
                notes = notesBarAction(state.hasNotesOrLink, actions.notes.onOpen),
                progress =
                    ProgressAction(
                        hasRecords = state.hasRecords,
                        onClick = actions.onProgressClick,
                    ).takeUnless { state.isLoading },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            SiblingTabs(
                titles = OverviewTab.entries.map { stringResource(it.title()) },
                selectedTab = state.tab.ordinal,
                onTabClick = { actions.onTabChange(OverviewTab.entries[it]) },
            )
            when (state.tab) {
                OverviewTab.History -> historyTab()
                OverviewTab.Graph -> graphTab()
            }
        }
    }
    state.notesPanel?.let { panel ->
        NotesPanelSheet(
            exerciseName = state.exerciseName,
            notes = state.exerciseNotes,
            link = state.exerciseLink,
            canOpenLink = state.canOpenExerciseLink,
            panel = panel,
            actions = actions.notes,
        )
    }
}

@PreviewLightDark
@Composable
private fun ExerciseOverviewPreview() {
    SetsmithTheme {
        ExerciseOverviewScreen(
            state =
                ExerciseOverviewUiState(
                    isLoading = false,
                    exerciseName = "Barbell Bench Press",
                    exerciseType = ExerciseType.WEIGHT_AND_REPS,
                    exerciseNotes = "Elbows tucked",
                ),
            actions = ExerciseOverviewActions(),
            historyTab = {},
            graphTab = {},
        )
    }
}
