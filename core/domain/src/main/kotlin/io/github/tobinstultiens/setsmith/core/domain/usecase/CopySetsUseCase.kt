package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.DropChains
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.SetOrigin
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import java.time.LocalDate
import javax.inject.Inject

/**
 * Copies sets of one exercise, for example from its history, to [date]. A copy carries the values only (weight,
 * reps, distance with its unit, time), not the comment. The copies go through [SaveSetUseCase], so they are
 * appended after the sets the exercise already has that day and follow the same rules as a new set. They are
 * added in the order the sets had: oldest date first, then the set order within a date. A copy never starts the
 * workout timer (LOG-10) or the rest timer (TLS-01, [SetOrigin.COPIED]).
 *
 * Drops (EFF-01): a set takes its drops among [sets][invoke] with it, stored with it in one transaction; a drop whose
 * set is not among them is not copied ([DropChains.followHeads]). A copy keeps what was planned for the set and loses
 * its effort, like its comment. A planned set is never copied this way: the history shows done sets only.
 */
class CopySetsUseCase
    @Inject
    constructor(
        private val saveSet: SaveSetUseCase,
    ) {
        /**
         * Returns how many sets were stored, a set with its drops once; a set whose values the save rule refuses is
         * skipped with its drops.
         */
        suspend operator fun invoke(
            exercise: Exercise,
            sets: List<WorkoutSet>,
            date: LocalDate,
        ): Int {
            val sorted = sets.sortedWith(compareBy({ it.date }, { it.order }, { it.id }))
            val taken = DropChains.followHeads(sorted.filterNot { it.isDrop }.map { it.id }, sorted)
            return DropChains.chains(sorted.filter { it.id in taken }).count { chain ->
                val head = chain.set
                saveSet(
                    exercise,
                    date,
                    SetValues.of(head),
                    SetOrigin.COPIED,
                    plan = head.plan,
                    drops = chain.drops.map { it.copy(date = date) },
                ) is SaveSetResult.Saved
            }
        }
    }
