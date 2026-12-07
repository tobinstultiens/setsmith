package io.github.tobinstultiens.setsmith.feature.log.training

import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.calc.SetError
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightSuggestion
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetPlan
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeightIncrement
import io.github.tobinstultiens.setsmith.shared.SupersetLabel

/**
 * What the training screen shows for one exercise on one day. Only the fields of [exerciseType] are shown; the
 * values of the others stay zero.
 *
 * @property unitSystem the unit system whose weight unit this exercise's weights are shown and entered in: the
 *   exercise's own weight unit resolved against the app's (`WeightUnitRules.resolve`). Distances do not use it.
 * @property weightIncrement the step of the weight field, in that unit: the exercise's own increment, else the app's
 *   (`ExerciseIncrement.resolve`).
 * @property weight the weight field, in the weight unit of [unitSystem].
 * @property distance the distance field, in [distanceUnit].
 * @property durationSeconds the time entry, in seconds.
 * @property sets the exercise's sets of the day, numbered from 1, each set's drops directly under it with its number
 *   (`DropChains.numbered`, EFF-03).
 * @property selectedSetId the set selected by hand and loaded into the fields, or null.
 * @property standingSetId the planned set the form stands on by itself while no set is selected by hand (EFF-06): its
 *   values were put in the fields and Save makes it done; null when the exercise has no planned set left.
 * @property canSave whether the field values may be stored as a set (see `SetValidation`).
 * @property saveError why the field values cannot be stored, or null when they can.
 * @property isConfirmingDelete whether the "delete this set?" dialog is open.
 * @property deletion what deleting the selected set takes along, for the confirmation: its drops (EFF-03).
 * @property drop the Drop button, its pop-up and the drop state of the form (EFF-03).
 * @property commentDialog the set comment dialog while it is open, or null.
 * @property markSetsComplete whether set rows have a checkbox and progress is shown (LOG-09).
 * @property dayExercises the day's exercises in workout order, for the exercise list; the current one is marked.
 * @property nextExerciseQuestion the open question whether to go to the next exercise with incomplete sets, or null.
 * @property showEffort whether the effort row and the sets' effort markers are shown (the setting "Track effort",
 *   EFF-02); while it is off the stored efforts stay as they are.
 * @property effort the effort row's choice, or null for none.
 * @property keepScreenOn whether the screen stays awake while this screen is shown (the setting "Keep screen on").
 * @property showRecords whether trophies are shown on the set rows (the setting "Track personal records").
 * @property recordNotice whether the "New personal record" notice is to be shown now; the screen calls
 *   `onRecordNoticeShown` when it starts showing it, which clears it. Never true while [showRecords] is false.
 * @property exerciseNotes the exercise's permanent notes (EXR-03), shown in the notes panel.
 * @property exerciseLink the exercise's link as stored, or empty.
 * @property canOpenExerciseLink whether [exerciseLink] may be opened (`ExerciseLink.canOpen`): false for an empty one
 *   and for one the link rule refuses, such as a `file:` address from a restored backup, which is shown as text only.
 * @property notesPanel the notes panel while it is open, or null; it only opens from the notes action.
 * @property restTimer the rest timer (TLS-01): the top bar's action, the panel and its permission question.
 * @property jump the member of the superset to show next after a new set was saved (LOG-11), or null; the screen calls
 *   `onJumpDone` and switches to it, replacing this screen.
 * @property recordNoticeExerciseName the exercise the waiting [recordNotice] is about when it is not this one (the
 *   record was set just before a superset jump brought the user here), else null.
 *
 * [target] is what the routine planned for the set the form is for (EFF-04): the selected set, else the planned set it
 * stands on; none in the drop state. The Reps label then ends in "target 8–12" and the effort row says "target 8".
 *
 * [suggestion] is the weight "Suggest the next weight" offers for that set (EFF-05, `withSuggestion`), in the weight
 * unit of [unitSystem], while it differs from [weight]; the Weight label line then ends in the chip "Try 62.5 kg".
 */
data class TrainingUiState(
    val isLoading: Boolean = true,
    val exerciseName: String = "",
    val exerciseType: ExerciseType? = null,
    val unitSystem: UnitSystem = UnitSystem.Default,
    val weightIncrement: Double = WeightIncrement.default(UnitSystem.Default),
    val weight: Double = 0.0,
    val reps: Int = 0,
    val distance: Double = 0.0,
    val distanceUnit: DistanceUnit = DistanceUnit.defaultFor(UnitSystem.Default),
    val durationSeconds: Long = 0,
    val sets: List<NumberedSet> = emptyList(),
    val selectedSetId: Long? = null,
    val standingSetId: Long? = null,
    val canSave: Boolean = false,
    val saveError: SetError? = null,
    val isConfirmingDelete: Boolean = false,
    val deletion: SetDeletionUi = SetDeletionUi(),
    val drop: DropUi = DropUi(),
    val commentDialog: SetCommentDialogUi? = null,
    val markSetsComplete: Boolean = false,
    val dayExercises: List<DayExerciseUi> = emptyList(),
    val nextExerciseQuestion: NextExerciseQuestionUi? = null,
    val keepScreenOn: Boolean = false,
    val showEffort: Boolean = true,
    val effort: Effort? = null,
    val showRecords: Boolean = true,
    val recordNotice: Boolean = false,
    val exerciseNotes: String = "",
    val exerciseLink: String = "",
    val canOpenExerciseLink: Boolean = false,
    val notesPanel: NotesPanelUi? = null,
    val restTimer: RestTimerUi = RestTimerUi(),
    val jump: SupersetJumpUi? = null,
    val recordNoticeExerciseName: String? = null,
    val suggestion: WeightSuggestion? = null,
) {
    /** Whether a done set is selected: the form changes it (Update, Delete). */
    val isEditing: Boolean get() = selectedSetId != null && !isPlannedSelected

    /** Whether a planned set is selected by hand (EFF-06): Save makes it done, Delete removes it, Drop is off. */
    val isPlannedSelected: Boolean
        get() = selectedSetId != null && sets.any { it.set.id == selectedSetId && it.set.isPlanned }

    /** The plan of the set the form is for (EFF-04): see the class. */
    val target: SetPlan
        get() {
            if (drop.active != null) return SetPlan.None
            val id = selectedSetId ?: standingSetId ?: return SetPlan.None
            return sets.firstOrNull { it.set.id == id }?.set?.plan ?: SetPlan.None
        }

    /** Whether the list has planned rows, so its foot says once what they are (EFF-06). */
    val hasPlannedSets: Boolean get() = sets.any { it.set.isPlanned }

    /**
     * Whether the hint "Tap a set to change it. Press and hold to reorder." is shown: with two sets or more to
     * reorder, a set and its drops counting as one (EFF-03).
     */
    val showsSetsHint: Boolean get() = sets.count { !it.isDrop } > 1

    /**
     * Whether the form offers the effort (since EFF-07 the effort chip on a label line): with [showEffort], but not for
     * a selected drop, which has none (EFF-03).
     */
    val showEffortRow: Boolean
        get() = showEffort && sets.none { it.set.id == selectedSetId && it.set.isDrop }

    /** Whether the notes action is shown filled: the exercise has notes or a link. */
    val hasNotesOrLink: Boolean get() = exerciseNotes.isNotEmpty() || exerciseLink.isNotEmpty()
}

/** The selected set as its delete confirmation names it: a drop ([isDrop]), or a set with [drops] drops. */
data class SetDeletionUi(
    val isDrop: Boolean = false,
    val drops: Int = 0,
)

/**
 * The dialog to add, change or delete the comment of set [setId]. [text] is what is in the field (the stored comment
 * when it was opened, then what was typed); [canDelete] is whether the set has a stored comment.
 */
data class SetCommentDialogUi(
    val setId: Long,
    val text: String,
    val canDelete: Boolean,
)

/**
 * One entry of the exercise list: an exercise of the day with its [progress], and whether it is the one shown.
 * [canMove] is false for the shown exercise before its first set, which is listed last and not part of the order.
 * [superset] is the superset it is in (LOG-11), or null.
 */
data class DayExerciseUi(
    val exerciseId: Long,
    val name: String,
    val progress: CompletionProgress,
    val isCurrent: Boolean,
    val canMove: Boolean = true,
    val superset: SupersetLabel? = null,
)

/**
 * "Jump between exercises" (LOG-11): show [exerciseId] next. [carriesRecordNotice] is whether the set just saved was a
 * new record whose notice is to be shown there.
 */
data class SupersetJumpUi(
    val exerciseId: Long,
    val carriesRecordNotice: Boolean,
)

/** The question "go to the next exercise?": [exerciseId] is the exercise that would be opened. */
data class NextExerciseQuestionUi(
    val exerciseId: Long,
    val name: String,
)
