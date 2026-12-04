package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.PlannedExercise
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedSuperset
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSuperset
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import java.time.LocalDate

/**
 * Supersets in routine days (RTN-03); `docs/calculations.md`, "Supersets in routines". A routine superset follows the
 * rules of a workout superset ([SupersetRules]: at least two members, each in at most one superset, a palette colour,
 * a name that is not empty) with routine exercises as its members, and is kept together in the day's order
 * ([SupersetOrder]). These functions say how supersets cross between a routine day and a workout.
 */
object RoutineSupersetRules {
    /**
     * What "Superset" does with the [selected] routine exercises of a day whose exercises are [dayOrder] (routine
     * exercise ids) and whose supersets are [supersets]: the rule of the workout ([SupersetRules.selection]) with
     * routine exercises as members.
     */
    fun selection(
        selected: Collection<Long>,
        dayOrder: Collection<Long>,
        supersets: Collection<RoutineSuperset>,
    ): SupersetSelection =
        SupersetRules.selection(
            selected,
            dayOrder,
            supersets.map { Superset(it.id, LocalDate.MIN, it.name, it.color, exerciseIds = it.routineExerciseIds) },
        )

    /** The superset of [supersets] that the routine exercise [routineExerciseId] is in, or null. */
    fun supersetOf(
        supersets: Collection<RoutineSuperset>,
        routineExerciseId: Long,
    ): RoutineSuperset? = supersets.firstOrNull { routineExerciseId in it.routineExerciseIds }

    /**
     * The supersets "Add from workout" makes among the [planned] exercises it adds from one logged day whose supersets
     * are [workoutSupersets]: each workout superset with at least [SupersetRules.MIN_EXERCISES] of its exercises among
     * them, with its name, colour and rest option, its members in the order they are added. The jump option is not
     * carried; a routine superset has none.
     */
    fun fromWorkout(
        planned: List<PlannedExercise>,
        workoutSupersets: List<Superset>,
    ): List<PlannedSuperset> =
        workoutSupersets.mapNotNull { superset ->
            val indexes = planned.indices.filter { planned[it].exerciseId in superset.exerciseIds }
            if (indexes.size >= SupersetRules.MIN_EXERCISES) {
                PlannedSuperset(superset.settings.copy(jumpBetweenExercises = true), indexes)
            } else {
                null
            }
        }

    /**
     * The supersets "Log all" recreates on [date] from the routine day's [supersets], when the routine exercises in
     * [logged] (routine exercise id to its exercise id) get at least one set; [dayOrder] is the day's routine exercise
     * ids in order. Each superset becomes a workout superset with its name, colour and rest option and the jump option
     * of a new one (on), whose exercises are those of its members that get sets, each once, in the day's order.
     *
     * An exercise is in at most one superset of a workout day, but the same exercise may be in two supersets of a
     * routine day (through two of its routine exercises). The first superset in the day's order (by its first member)
     * gets such an exercise; a later one keeps only the exercises no earlier one took. A superset with fewer than
     * [SupersetRules.MIN_EXERCISES] exercises left is not recreated, and then takes none. The result is in the day's
     * order. Where they land is [SupersetTransfer.carried]'s rule: a new superset beside any the workout already has,
     * never merged into one.
     */
    fun forLog(
        supersets: List<RoutineSuperset>,
        logged: Map<Long, Long>,
        dayOrder: List<Long>,
        date: LocalDate,
    ): List<Superset> {
        val position = dayOrder.withIndex().associate { (index, id) -> id to index }
        val taken = mutableSetOf<Long>()
        return supersets
            .sortedBy { superset -> superset.routineExerciseIds.minOfOrNull { position[it] ?: Int.MAX_VALUE } }
            .mapNotNull { superset ->
                val exerciseIds =
                    superset.routineExerciseIds
                        .sortedBy { position[it] ?: Int.MAX_VALUE }
                        .mapNotNull { logged[it] }
                        .distinct()
                        .filterNot { it in taken }
                if (exerciseIds.size < SupersetRules.MIN_EXERCISES) return@mapNotNull null
                taken += exerciseIds
                Superset(
                    id = superset.id,
                    date = date,
                    name = superset.name,
                    color = superset.color,
                    exerciseIds = exerciseIds,
                    restAfterFullRound = superset.restAfterFullRound,
                )
            }
    }
}
