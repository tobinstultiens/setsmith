package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDaySnapshot
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMovePlan

/** What a day holds besides its sets, and so what a move of its whole workout takes along: comment and/or time. */
enum class DayExtras {
    COMMENT_AND_TIME,
    COMMENT,
    TIME,
    NEITHER,
    ;

    companion object {
        fun of(
            hasComment: Boolean,
            hasTime: Boolean,
        ): DayExtras =
            when {
                hasComment && hasTime -> COMMENT_AND_TIME
                hasComment -> COMMENT
                hasTime -> TIME
                else -> NEITHER
            }

        /** The extras of the day [snapshot] was taken of. */
        fun of(snapshot: WorkoutDaySnapshot): DayExtras = of(snapshot.comment != null, snapshot.time != null)
    }
}

/** The sentence under the hint of the move review that says what happens to the day's comment and time (GAP-02). */
enum class MoveReviewNote {
    /** Every set is ticked, so the workout comment and the workout time move too. */
    WHOLE_COMMENT_AND_TIME,

    /** Every set is ticked, so the workout comment moves too (the day has no time). */
    WHOLE_COMMENT,

    /** Every set is ticked, so the workout time moves too (the day has no comment). */
    WHOLE_TIME,

    /** Only the ticked sets move; the workout comment and the workout time stay. */
    PART_COMMENT_AND_TIME,

    /** Only the ticked sets move; the workout comment stays (the day has no time). */
    PART_COMMENT,

    /** Only the ticked sets move; the workout time stays (the day has no comment). */
    PART_TIME,

    /** Only the ticked sets move; the day has neither a comment nor a time. */
    PART_ONLY_SETS,
}

/**
 * What the move review (GAP-02) says about the workout comment and time, decided here and not on the screen: only for
 * what the day has (`docs/calculations.md`, "Moving part of a workout"), and nothing when every set moves and the day
 * has neither.
 */
object MoveReview {
    /** The note for a day with [extras] when every set is ticked ([allTicked]) or not; null for no sentence. */
    fun note(
        allTicked: Boolean,
        extras: DayExtras,
    ): MoveReviewNote? =
        if (allTicked) {
            when (extras) {
                DayExtras.COMMENT_AND_TIME -> MoveReviewNote.WHOLE_COMMENT_AND_TIME
                DayExtras.COMMENT -> MoveReviewNote.WHOLE_COMMENT
                DayExtras.TIME -> MoveReviewNote.WHOLE_TIME
                DayExtras.NEITHER -> null
            }
        } else {
            when (extras) {
                DayExtras.COMMENT_AND_TIME -> MoveReviewNote.PART_COMMENT_AND_TIME
                DayExtras.COMMENT -> MoveReviewNote.PART_COMMENT
                DayExtras.TIME -> MoveReviewNote.PART_TIME
                DayExtras.NEITHER -> MoveReviewNote.PART_ONLY_SETS
            }
        }

    /**
     * Whether the move [asked] about, which kept sets on the day, has become a move of the whole workout in [now]:
     * the kept sets are gone. The move is not kept partial; the comment and time go along as the rules say, and the
     * question says so.
     */
    fun becameWhole(
        asked: WorkoutMovePlan,
        now: WorkoutMovePlan,
    ): Boolean = !asked.isWholeWorkout && now.isWholeWorkout
}
