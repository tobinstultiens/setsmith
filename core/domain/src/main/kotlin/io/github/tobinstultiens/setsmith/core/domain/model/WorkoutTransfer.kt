package io.github.tobinstultiens.setsmith.core.domain.model

import java.time.LocalDate

/**
 * One set of the source day ticked for "Copy workout" (LOG-08): the stored set [setId] and the [values] its copy
 * gets. Values the user did not change are the source's own, bit for bit (`SetValues.of`).
 */
data class CopyPick(
    val setId: Long,
    val values: SetValues,
)

/**
 * What "Copy workout" was asked to do (LOG-08): copy the [picks] of the day [source] to the day [target]. [seen] is
 * every set of the source day as the screen showed it when the user tapped Copy, and [seenSupersets] its supersets
 * (LOG-11); the write refuses when the source day is no longer that (`WorkoutTransfer.sourceIsUnchanged`,
 * `SupersetTransfer.isUnchanged`).
 */
data class WorkoutCopyRequest(
    val source: LocalDate,
    val target: LocalDate,
    val seen: List<WorkoutSet>,
    val picks: List<CopyPick>,
    val seenSupersets: List<Superset> = emptyList(),
)

/** The outcome of a copy of logged sets to another day. */
sealed interface WorkoutCopyResult {
    /** The copies were stored as [sets] (with their new ids, in the order they were added) from the day [source]. */
    data class Copied(
        val source: LocalDate,
        val sets: List<WorkoutSet>,
    ) : WorkoutCopyResult

    /** Nothing was written: the source day changed (a set added, deleted or changed) since the user saw it. */
    data object SourceChanged : WorkoutCopyResult

    /** Nothing was written: there is nothing to copy (no set ticked, no earlier workout, or a day onto itself). */
    data object NothingToCopy : WorkoutCopyResult

    /** Nothing was written: the values for the set [setId] may not be saved for its exercise (`SetValidation`). */
    data class InvalidValues(
        val setId: Long,
    ) : WorkoutCopyResult
}

/**
 * One day of a move as the user was shown it (LOG-08): the ids of its sets (ascending), how many exercises they
 * belong to, its workout comment, its supersets (LOG-11) as `SupersetTransfer.fingerprint` writes them, so a
 * superset changed meanwhile on either day is noticed like a changed set, and its workout time (LOG-10), so a timer
 * started, stopped or corrected meanwhile is noticed too. [uncountedSets] of [setIds] are drops and planned sets
 * (EFF-01), which are moved but not counted: a set with its drops is one set, a planned set counts nowhere.
 */
data class WorkoutDaySnapshot(
    val setIds: List<Long>,
    val exerciseCount: Int,
    val comment: String?,
    val supersets: String = "",
    val time: WorkoutTime? = null,
    val uncountedSets: Int = 0,
) {
    /** How many sets the day holds as sets are counted ([uncountedSets] left out). */
    val setCount: Int get() = setIds.size - uncountedSets

    /** True when the day has neither sets nor a workout comment. */
    val isEmpty: Boolean get() = setIds.isEmpty() && comment == null

    companion object {
        val Empty = WorkoutDaySnapshot(emptyList(), 0, null)
    }
}

/**
 * "Move workout" from [from] to [to] (LOG-08) as the user confirms it: what [moved] and what the [target] day holds.
 * [kept] are the ids (ascending) of the sets of [from] the user unticked in the review (GAP-02), which stay; empty
 * when the whole workout moves. Built by `WorkoutMove.plan`; the write builds it again in its transaction, with the
 * same [kept], and moves nothing unless it is equal.
 */
data class WorkoutMovePlan(
    val from: LocalDate,
    val to: LocalDate,
    val moved: WorkoutDaySnapshot,
    val target: WorkoutDaySnapshot,
    val kept: List<Long> = emptyList(),
) {
    /** Every set of the day moves, and with them the workout comment and the workout time. */
    val isWholeWorkout: Boolean get() = kept.isEmpty()
}

/** Why a move is not done; see `WorkoutMove.refusal`. */
enum class MoveRefusal {
    /** The target is the day the workout is on. */
    SAME_DAY,

    /** The day has no sets to move. */
    NOTHING_TO_MOVE,

    /** The two workout comments joined would be longer than a comment may be; no text is ever dropped. */
    COMMENT_TOO_LONG,
}

/** The outcome of a move whose [WorkoutMovePlan] the user confirmed. */
sealed interface WorkoutMoveResult {
    /** Everything in [plan] moved. */
    data class Moved(
        val plan: WorkoutMovePlan,
    ) : WorkoutMoveResult

    /** Nothing moved: one of the two days changed since the user saw it; [current] is what they hold now. */
    data class Changed(
        val current: WorkoutMovePlan,
    ) : WorkoutMoveResult

    /** Nothing moved, for [reason]. */
    data class Refused(
        val reason: MoveRefusal,
    ) : WorkoutMoveResult
}
