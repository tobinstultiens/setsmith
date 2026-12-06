package io.github.tobinstultiens.setsmith.feature.log.home

import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseFilter
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseReplacement
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.calc.RelativeDay
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCount
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetSelection
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseRemoval
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.shared.SupersetLabel
import java.time.LocalDate

/**
 * What the home screen shows: the selected day, the exercises logged on it and whether Back asks before the app
 * is left ([confirmBeforeExit], SET-01). [isLoading] is true until the first workout has been read, so the empty state does not flash.
 * [showProgress] is whether "Mark sets complete" is on, so each exercise shows its [HomeExerciseUi.progress].
 * [showEffort] is whether "Track effort" is on, so a set with an effort shows its marker "@8" (EFF-02).
 * [workoutComment] is the comment on the day's workout, or null; [commentDialog] is the dialog to change it while
 * it is open. [selection] is selection mode (LOG-07) while it is on, else null. [transfer] is copying, moving and
 * sharing the workout (LOG-08). [supersets] are the superset dialogs and message (LOG-11); which superset each exercise
 * is in is on the exercise ([HomeExerciseUi.superset]). [timer] is the day's workout timer (LOG-10), null until read.
 * [plannedCount] is how many planned sets the day has (EFF-06, a set with its planned drops once), which offers
 * "Remove planned sets" in the menu; [removePlanned] is the number its open question names, or null while closed.
 */
data class HomeUiState(
    val date: LocalDate,
    val relativeDay: RelativeDay = RelativeDay.OTHER,
    val isLoading: Boolean = true,
    val exercises: List<HomeExerciseUi> = emptyList(),
    val unitSystem: UnitSystem = UnitSystem.Default,
    val confirmBeforeExit: Boolean = false,
    val showProgress: Boolean = false,
    val showEffort: Boolean = true,
    val workoutComment: String? = null,
    val commentDialog: WorkoutCommentDialogUi? = null,
    val selection: HomeSelectionUi? = null,
    val transfer: HomeTransferUi = HomeTransferUi(),
    val supersets: HomeSupersetUi = HomeSupersetUi(),
    val timer: HomeTimerUi? = null,
    val plannedCount: Int = 0,
    val removePlanned: Int? = null,
) {
    val isEmpty: Boolean get() = !isLoading && exercises.isEmpty()

    /** Move and share are offered only for a day with sets. */
    val hasSets: Boolean get() = exercises.isNotEmpty()

    val isSelecting: Boolean get() = selection != null
}

/**
 * Selection mode on the home screen: the selected [exerciseIds] (in the order they were selected), whether the
 * reorder list is open, and the open delete question, if any. [replacement] is what the exercise picker may offer to
 * replace the selected exercise with ([ExerciseReplacement.candidates]); it is only there with exactly one
 * exercise selected, so Replace is only offered then. [supersetAction] is what "Superset" does with the selection
 * (`SupersetRules.selection`): create a superset, add to one, or nothing (then it is not offered).
 */
data class HomeSelectionUi(
    val exerciseIds: List<Long>,
    val isReordering: Boolean = false,
    val deletion: HomeDeletionUi? = null,
    val replacement: ExerciseFilter? = null,
    val supersetAction: SupersetSelection = SupersetSelection.None,
) {
    val count: Int get() = exerciseIds.size

    val canReplace: Boolean get() = replacement != null
}

/**
 * The question whether to delete the selected exercises from this day: what that removes, and whether it
 * [hasChanged] since the user was last asked (then nothing was deleted and the new counts are asked again).
 */
data class HomeDeletionUi(
    val removal: WorkoutExerciseRemoval,
    val hasChanged: Boolean = false,
)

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
    val isSelected: Boolean = false,
    val superset: SupersetLabel? = null,
) {
    /**
     * The count beside the name, or null for none: "2/3" while sets are ticked off ([showProgress]), and planned sets
     * named beside the done ones (EFF-06), "2 sets, 1 planned" or "1/2, 1 planned".
     */
    fun count(showProgress: Boolean): SetCount? =
        SetCount.of(progress, showProgress).takeIf { showProgress || progress.planned > 0 }
}

/** The dialog to add, change or delete the workout comment: [text] is what is in the field, [canDelete] whether a comment is stored. */
data class WorkoutCommentDialogUi(
    val text: String,
    val canDelete: Boolean,
)
