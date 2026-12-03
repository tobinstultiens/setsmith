package io.github.tobinstultiens.setsmith.feature.log.home

import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.calc.RelativeDay
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.time.LocalDate

/**
 * What the home screen shows: the selected day, the exercises logged on it and the theme choice listed in the
 * overflow menu. [isLoading] is true until the first workout has been read, so the empty state does not flash.
 * [showProgress] is whether "Mark sets complete" is on, so each exercise shows its [HomeExerciseUi.progress].
 * [workoutComment] is the comment on the day's workout, or null; [commentDialog] is the dialog to change it while
 * it is open.
 */
data class HomeUiState(
    val date: LocalDate,
    val relativeDay: RelativeDay = RelativeDay.OTHER,
    val isLoading: Boolean = true,
    val exercises: List<HomeExerciseUi> = emptyList(),
    val unitSystem: UnitSystem = UnitSystem.Default,
    val themeMode: ThemeMode = ThemeMode.Default,
    val showProgress: Boolean = false,
    val workoutComment: String? = null,
    val commentDialog: WorkoutCommentDialogUi? = null,
) {
    val isEmpty: Boolean get() = !isLoading && exercises.isEmpty()
}

/**
 * One exercise of the day. [categoryName] and [categoryColor] are null when the display options hide them
 * (or the category no longer exists); [sets] are the ones the display options select, while [progress] counts all
 * of the exercise's sets of the day. [weightUnits] is the unit
 * system whose weight unit its weights are shown in (`WeightUnitRules.resolve`).
 */
data class HomeExerciseUi(
    val exerciseId: Long,
    val name: String,
    val type: ExerciseType,
    val categoryName: String?,
    val categoryColor: Int?,
    val sets: List<NumberedSet>,
    val progress: CompletionProgress = CompletionProgress(0, 0),
    val weightUnits: UnitSystem = UnitSystem.Default,
)

/** The dialog to add, change or delete the workout comment: [text] is what is in the field, [canDelete] whether a comment is stored. */
data class WorkoutCommentDialogUi(
    val text: String,
    val canDelete: Boolean,
)
