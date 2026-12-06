package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/**
 * Rounds of a superset (LOG-11 with TLS-01): with "Rest after a full round" on, the rest timer starts automatically
 * only when a round is complete. See `docs/calculations.md`, "Rest timer".
 */
object SupersetRounds {
    /**
     * The sets of [exerciseId] among a day's [daySets] that count for rounds: all of them, or only the ticked ones
     * when [countTickedOnly] ("Mark sets complete" is on, so a set is done when it is ticked). A set with its drops is
     * one set, and planned sets do not count ([SetCounting.counted]).
     */
    fun doneSets(
        daySets: Collection<WorkoutSet>,
        exerciseId: Long,
        countTickedOnly: Boolean,
    ): Int =
        SetCounting
            .counted(daySets.filter { it.exerciseId == exerciseId })
            .count { !countTickedOnly || it.isCompleted }

    /**
     * Whether the save or tick of a set of [exerciseId] completed a round of [superset]: afterwards ([daySets] are the
     * day's sets after it) the exercise has done N sets, N is at least one, and every member of the superset has done
     * at least N sets ([doneSets]). The exercise is a member of [superset]; otherwise there is no round and the
     * answer is false.
     *
     * With uneven set counts this means: the round completes when the member with the fewest sets catches up. With
     * members A and B where A has 3 sets and B 2, B's third set completes the third round; A's fourth set completes
     * none until B has 4 too.
     */
    fun isRoundComplete(
        superset: Superset,
        daySets: Collection<WorkoutSet>,
        exerciseId: Long,
        countTickedOnly: Boolean,
    ): Boolean {
        if (exerciseId !in superset.exerciseIds) return false
        val round = doneSets(daySets, exerciseId, countTickedOnly)
        return round >= 1 && superset.exerciseIds.all { doneSets(daySets, it, countTickedOnly) >= round }
    }
}
