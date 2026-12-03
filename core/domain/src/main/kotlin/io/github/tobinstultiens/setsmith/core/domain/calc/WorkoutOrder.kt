package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import java.time.LocalDate

/**
 * The order of a day's workout: which exercise comes first and in which order its sets are (LOG-07). Every screen
 * and file that lists a day's exercises (the home screen, the training screen's exercise list, the calendar, the
 * CSV export, "Add from workout") shows them in this order.
 *
 * - The exercises of a date are ordered by [WorkoutSet.exercisePosition], which all sets of one exercise on one
 *   date share. Equal positions fall back to the order the exercises were first logged that day (the lowest set
 *   id), which is the order every day had before the order could be changed.
 * - The sets of an exercise on a date are ordered by [WorkoutSet.order], then by id, and numbered from 1.
 * - A new set of an exercise that already has sets that day takes the exercise's position
 *   ([positionForNewSet]); the first set of an exercise on a day puts it after the day's other exercises.
 * - An exercise whose last set of the day is deleted is no longer in the order; logged again, it comes back at
 *   the end.
 * - Reordering sets renumbers them 1, 2, 3, ... in the new order ([renumbered]); reordering exercises gives them
 *   the positions 0, 1, 2, ... ([positions]). Both reconcile the requested order with what is stored at that
 *   moment ([ListOrdering.reconcile]), so a set or exercise added or deleted meanwhile is neither lost nor brought
 *   back.
 *
 * The database applies the same order in SQL (`WorkoutSetDao`); tests check that both agree.
 */
object WorkoutOrder {
    /** [sets] (of one or more dates) by date, then in workout order within each date. */
    fun sort(sets: List<WorkoutSet>): List<WorkoutSet> {
        val firstLogged = sets.groupBy { it.date to it.exerciseId }.mapValues { (_, group) -> group.minOf { it.id } }
        return sets.sortedWith(
            compareBy<WorkoutSet>(
                { it.date },
                { it.exercisePosition },
                { firstLogged.getValue(it.date to it.exerciseId) },
                { it.order },
                { it.id },
            ),
        )
    }

    /** The exercises of one day's [sets] in workout order, each once. */
    fun exerciseIds(sets: List<WorkoutSet>): List<Long> = sort(sets).map { it.exerciseId }.distinct()

    /** The sets of [exerciseId] on [date] among [sets], in set order. */
    fun setsOf(
        sets: List<WorkoutSet>,
        date: LocalDate,
        exerciseId: Long,
    ): List<WorkoutSet> =
        sets
            .filter { it.date == date && it.exerciseId == exerciseId }
            .sortedWith(compareBy({ it.order }, { it.id }))

    /**
     * The [WorkoutSet.exercisePosition] of a new set of [exerciseId] on a day that holds [daySets]: the position its
     * exercise already has that day, or one after the highest position of the day (0 on an empty day).
     */
    fun positionForNewSet(
        daySets: List<WorkoutSet>,
        exerciseId: Long,
    ): Int =
        daySets.firstOrNull { it.exerciseId == exerciseId }?.exercisePosition
            ?: ((daySets.maxOfOrNull { it.exercisePosition } ?: -1) + 1)

    /**
     * The set order (1, 2, 3, ...) of each set id when the user asked for [requested] while the exercise's sets of
     * the day are [stored] (both first to last).
     */
    fun renumbered(
        requested: List<Long>,
        stored: List<Long>,
    ): Map<Long, Int> =
        ListOrdering
            .reconcile(requested, stored)
            .withIndex()
            .associate { (index, id) -> id to index + 1 }

    /**
     * The exercise position (0, 1, 2, ...) of each exercise id when the user asked for [requested] while the day's
     * exercises are [stored] (both first to last).
     */
    fun positions(
        requested: List<Long>,
        stored: List<Long>,
    ): Map<Long, Int> =
        ListOrdering
            .reconcile(requested, stored)
            .withIndex()
            .associate { (index, id) -> id to index }
}
