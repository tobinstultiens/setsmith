package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

/**
 * The callbacks of the exercise overview. [onRecordsClick] and [onStatisticsClick] open those screens of the exercise;
 * [notes] drive the notes action and its panel.
 */
data class ExerciseOverviewActions(
    val onBackClick: () -> Unit = {},
    val onTabChange: (OverviewTab) -> Unit = {},
    val onRecordsClick: () -> Unit = {},
    val onStatisticsClick: () -> Unit = {},
    val notes: TrainingNotesActions = TrainingNotesActions(),
)

private fun OverviewTab.title(): Int =
    when (this) {
        OverviewTab.History -> R.string.training_tab_history
        OverviewTab.Graph -> R.string.training_tab_graph
    }

/**
 * The exercise overview: one exercise outside a workout, with the same History and Graph tabs as the training screen
 * ([historyTab] and [graphTab] are those tabs' content), and in the top bar the exercise's notes and link and a menu
 * with its Records (weight and reps only) and Statistics. There is no Track tab and no way to log a set.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
            TopAppBar(
                title = { Text(state.exerciseName) },
                navigationIcon = {
                    IconButton(onClick = actions.onBackClick) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    NotesAction(state.hasNotesOrLink, actions.notes.onOpen)
                    if (!state.isLoading) {
                        RecordsMenu(
                            onRecordsClick = actions.onRecordsClick.takeIf { state.hasRecords },
                            onOneRepMaxClick = null,
                            onSetCalculatorClick = null,
                            onPlateCalculatorClick = null,
                            onStatisticsClick = actions.onStatisticsClick,
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            ExerciseTabs(
                titles = OverviewTab.entries.map { it.title() },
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
