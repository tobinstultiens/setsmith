package io.github.tobinstultiens.setsmith.core.domain.usecase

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
 */
class CopySetsUseCase
    @Inject
    constructor(
        private val saveSet: SaveSetUseCase,
    ) {
        /** Returns how many sets were stored; a set whose values the save rule refuses is skipped. */
        suspend operator fun invoke(
            exercise: Exercise,
            sets: List<WorkoutSet>,
            date: LocalDate,
        ): Int =
            sets
                .sortedWith(compareBy({ it.date }, { it.order }, { it.id }))
                .count { saveSet(exercise, date, SetValues.of(it), SetOrigin.COPIED) is SaveSetResult.Saved }
    }
