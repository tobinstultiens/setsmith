package io.github.tobinstultiens.setsmith.core.domain.model

import java.time.LocalDate

/**
 * What part of the workout history a bulk delete (DAT-04) removes. What each choice covers, set by set and comment
 * by comment, is `HistoryCoverage`.
 */
sealed interface HistoryScope {
    /** All workout history: every logged set, every workout comment and every workout time (LOG-10). */
    data object All : HistoryScope

    /**
     * The workouts from [start] to [end], both days included: their sets and the workout comments and workout times
     * of those days.
     * Built through `HistoryDeletionRules.rangeScope`, which refuses a range that ends before it starts.
     */
    data class DateRange(
        val start: LocalDate,
        val end: LocalDate,
    ) : HistoryScope {
        init {
            require(start <= end) { "The range ends before it starts: $start to $end" }
        }
    }

    /** Every set logged for the exercise [exerciseId]. Workout comments and workout times stay. */
    data class OneExercise(
        val exerciseId: Long,
    ) : HistoryScope
}

/**
 * What a delete of one [HistoryScope] removes, counted at one moment.
 *
 * @property sets the logged sets that are deleted, with their comments, ticks and record marks: done sets, a set with
 * its drops once (EFF-01). Planned sets are not deleted (`HistoryCoverage.deletedSets`).
 * @property setsWithComments how many of the deleted done sets (drops included) carry a comment.
 * @property emptiedDays the days that have sets now and are left without any; a day that keeps planned sets is not.
 * @property workoutComments the per-day workout comments that are deleted.
 * @property workoutTimes the per-day workout times (LOG-10) that are deleted, a running timer included.
 */
data class HistoryCounts(
    val sets: Int,
    val setsWithComments: Int,
    val emptiedDays: Int,
    val workoutComments: Int,
    val workoutTimes: Int = 0,
) {
    /** True if the delete would remove nothing; the screen then says so and offers no delete. */
    val isEmpty: Boolean get() = sets == 0 && workoutComments == 0 && workoutTimes == 0

    companion object {
        val None = HistoryCounts(sets = 0, setsWithComments = 0, emptiedDays = 0, workoutComments = 0)
    }
}

/** The outcome of a bulk delete of workout history that the user confirmed with the counts they were shown. */
sealed interface HistoryDeletion {
    /** Exactly [removed] was deleted, and the personal record marks were rebuilt in the same transaction. */
    data class Deleted(
        val removed: HistoryCounts,
    ) : HistoryDeletion

    /**
     * Nothing was deleted because the history no longer holds what the user confirmed; [current] is what it holds
     * now and has to be confirmed instead.
     */
    data class Changed(
        val current: HistoryCounts,
    ) : HistoryDeletion
}
