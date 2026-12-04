package io.github.tobinstultiens.setsmith.feature.log.training

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import java.time.LocalDate

/** The two tabs of the exercise overview. There is no Track tab: nothing is logged here. */
enum class OverviewTab {
    History,
    Graph,
}

/**
 * What the exercise overview shows for one exercise outside a workout.
 *
 * @property tab the chosen tab; kept across rotation and the app being killed.
 * @property latestDay the most recent day the exercise was logged, or null when it never was. The statistics opened
 *   from here are relative to it (their "workout" period is that day), and have no "workout" period without it.
 * @property exerciseNotes the exercise's permanent notes, shown in the notes panel.
 * @property exerciseLink the exercise's link as stored, or empty.
 * @property canOpenExerciseLink whether [exerciseLink] may be opened (`ExerciseLink.canOpen`).
 * @property notesPanel the notes panel while it is open, or null; it only opens from the notes action.
 */
data class ExerciseOverviewUiState(
    val isLoading: Boolean = true,
    val exerciseName: String = "",
    val exerciseType: ExerciseType? = null,
    val tab: OverviewTab = OverviewTab.History,
    val latestDay: LocalDate? = null,
    val exerciseNotes: String = "",
    val exerciseLink: String = "",
    val canOpenExerciseLink: Boolean = false,
    val notesPanel: NotesPanelUi? = null,
) {
    /** Whether the notes action is shown filled: the exercise has notes or a link. */
    val hasNotesOrLink: Boolean get() = exerciseNotes.isNotEmpty() || exerciseLink.isNotEmpty()

    /** Records exist for exercises with weight and reps only. */
    val hasRecords: Boolean get() = exerciseType == ExerciseType.WEIGHT_AND_REPS
}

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
