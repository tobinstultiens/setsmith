package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Superset

/** A superset of a source day as it lands on the target day of a copy or move: [source] with [exerciseIds]. */
data class CarriedSuperset(
    val source: Superset,
    val exerciseIds: List<Long>,
)

/**
 * Supersets when a workout is copied or moved (LOG-08 with LOG-11), and "Copy superset". See `docs/calculations.md`,
 * "Supersets".
 *
 * - **Move** carries each superset of the day to the target day as it is (same superset, name, colour and options);
 *   a name the target day already has for another superset is allowed (names need not be unique).
 * - **Copy** ("Copy workout", "Copy previous workout", "Copy superset") recreates each superset on the target day as
 *   a new superset with the same name, colour and options, for the members that were copied, when at least
 *   [SupersetRules.MIN_EXERCISES] of them were.
 * - **On both:** a member that is already in a superset on the target day stays in it where it is, and is not
 *   in the carried superset. A member already on the target day in no superset joins the carried superset. A
 *   carried superset left with fewer than [SupersetRules.MIN_EXERCISES] members is not created (a copy) or
 *   dissolved (a move); the sets are copied or moved all the same. The target day's order then puts each carried
 *   superset together where its first member is ([SupersetOrder.grouped]).
 */
object SupersetTransfer {
    /**
     * The supersets of [incoming] as they land on a day whose supersets are [targetSupersets], when the exercises
     * [arriving] get sets there (all of a moved day; those with a copied set for a copy). One entry per superset that
     * keeps at least [SupersetRules.MIN_EXERCISES] members, in the order of [incoming], members in their order. An
     * exercise is carried in the first of [incoming] that keeps it, never in two.
     */
    fun carried(
        incoming: List<Superset>,
        arriving: Collection<Long>,
        targetSupersets: Collection<Superset>,
    ): List<CarriedSuperset> {
        val taken = targetSupersets.flatMapTo(mutableSetOf()) { it.exerciseIds }
        // An exercise an earlier incoming superset took is not in a later one either: one superset per exercise and
        // day. Incoming supersets of one workout day never share one; this keeps any other caller from writing two.
        return incoming.mapNotNull { superset ->
            val members = superset.exerciseIds.filter { it in arriving && it !in taken }
            if (members.size >= SupersetRules.MIN_EXERCISES) {
                taken += members
                CarriedSuperset(superset, members)
            } else {
                null
            }
        }
    }

    /**
     * Whether the supersets of a day are still what the user saw: the same supersets with the same names, colours,
     * options and members in the same order. Used by the changed-source guards of copy and move.
     */
    fun isUnchanged(
        seen: Collection<Superset>,
        now: Collection<Superset>,
    ): Boolean = fingerprint(seen) == fingerprint(now)

    /**
     * A text that is equal for two lists of supersets exactly when [isUnchanged] says they are the same, so the
     * question before a move can keep what it showed across the process being killed.
     */
    fun fingerprint(supersets: Collection<Superset>): String =
        supersets.sortedBy { it.id }.joinToString(";") { superset ->
            listOf(
                superset.id,
                superset.date,
                superset.name.length,
                superset.name,
                superset.color,
                superset.jumpBetweenExercises,
                superset.restAfterFullRound,
                superset.exerciseIds.joinToString(","),
            ).joinToString("|")
        }
}
