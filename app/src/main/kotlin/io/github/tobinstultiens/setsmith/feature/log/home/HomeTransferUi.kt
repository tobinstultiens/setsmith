package io.github.tobinstultiens.setsmith.feature.log.home

import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutShare
import io.github.tobinstultiens.setsmith.core.domain.model.MoveRefusal
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMovePlan
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import java.time.LocalDate

/**
 * Copy, move and share a workout (LOG-08) on the home screen.
 *
 * [previousWorkout] is the latest day with sets before the selected one, which "Copy previous workout" copies; null
 * when there is none, and then it is not offered. [message] is what the last copy or move did, or why it did not
 * happen, until the screen has shown it. [copySource] asks the screen to open the copy screen from that day; it is
 * cleared once opened. [move] is the open question before moving onto a day with a workout, [share] the open share
 * dialog, and [shareRequest] the workout to hand to the share sheet, until it was handed over.
 */
data class HomeTransferUi(
    val previousWorkout: LocalDate? = null,
    val message: HomeTransferMessage? = null,
    val copySource: LocalDate? = null,
    val move: HomeMoveUi? = null,
    val share: HomeShareUi? = null,
    val shareRequest: WorkoutShare? = null,
) {
    val hasPrevious: Boolean get() = previousWorkout != null
}

/** What a copy or move did, or why it did not happen; shown once on the home screen. */
sealed interface HomeTransferMessage {
    /** "Copy previous workout" added [setCount] sets of [source]. */
    data class CopiedPrevious(
        val source: LocalDate,
        val setCount: Int,
    ) : HomeTransferMessage

    /** The day [source] picked to copy from has no sets. */
    data class SourceEmpty(
        val source: LocalDate,
    ) : HomeTransferMessage

    /** The day picked to copy from is the selected day itself. */
    data object SourceIsTarget : HomeTransferMessage

    /** There is no earlier workout to copy (any more). */
    data object NoPreviousWorkout : HomeTransferMessage

    /** The day picked to move to is the selected day itself. */
    data object MoveToSameDay : HomeTransferMessage

    /** The selected day has no sets to move (any more). */
    data object NothingToMove : HomeTransferMessage

    /** The workout of [from] was moved to the day now selected. */
    data class Moved(
        val from: LocalDate,
    ) : HomeTransferMessage
}

/**
 * The question before the selected day's workout moves onto [plan]'s target, which already has sets or a comment.
 * [hasChanged] is true when either day changed since the user was last asked (nothing was moved). [refusal] is set
 * when the move is not allowed as it is: the joined comment would be too long, so only closing is offered.
 */
data class HomeMoveUi(
    val plan: WorkoutMovePlan,
    val hasChanged: Boolean = false,
    val refusal: MoveRefusal? = null,
) {
    /** Both days have a workout comment, so they are joined. */
    val joinsComments: Boolean get() = plan.moved.comment != null && plan.target.comment != null
}

/** The share dialog with the two remembered [options]. */
data class HomeShareUi(
    val options: WorkoutShareOptions,
)

/**
 * What copying, moving and sharing a workout (LOG-08) does on the home screen. [onCopyWorkoutClick] and
 * [onMoveWorkoutClick] open the calendar to pick a day; the other actions go to the ViewModel.
 */
data class HomeTransferActions(
    val onCopyWorkoutClick: () -> Unit = {},
    val onCopyPreviousClick: () -> Unit = {},
    val onMoveWorkoutClick: () -> Unit = {},
    val onShareWorkoutClick: () -> Unit = {},
    val onMessageShown: () -> Unit = {},
    val onMoveConfirm: () -> Unit = {},
    val onMoveDismiss: () -> Unit = {},
    val onShareOptionsChange: (WorkoutShareOptions) -> Unit = {},
    val onShareConfirm: () -> Unit = {},
    val onShareDismiss: () -> Unit = {},
)
