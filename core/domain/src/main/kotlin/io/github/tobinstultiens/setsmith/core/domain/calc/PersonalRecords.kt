package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import java.time.LocalDate

/**
 * The actual record of one rep count: the heaviest weight lifted for exactly [reps] repetitions, held by [set].
 * [isFaded] when a set with the same or more weight and more reps exists, which makes this record less
 * meaningful; a faded record carries no trophy.
 */
data class ActualRecord(
    val reps: Int,
    val set: WorkoutSet,
    val isFaded: Boolean,
)

/** One line of the estimated records view: [reps]RM, the [weightKg] that many reps are worth. */
data class EstimatedRecord(
    val reps: Int,
    val weightKg: Double,
)

/**
 * The estimated records of an exercise: the best estimated 1RM ([oneRepMaxKg]), the set it comes from, and the
 * 1RM to 15RM derived from it by [OneRepMax.weightForReps].
 */
data class EstimatedRecords(
    val oneRepMaxKg: Double,
    val source: WorkoutSet,
    val byReps: List<EstimatedRecord>,
)

/**
 * Which sets are personal records, and the two records views (PRG-02). The rules are in `docs/calculations.md`.
 * All functions are pure: the same sets give the same answer, whatever order they come in. Drops and planned sets
 * never hold a record, an estimate or the top set ([SetCounting.bests]); every function leaves them out itself.
 */
object PersonalRecords {
    /** Earliest first: by date, then position within the day, then id. */
    internal val earliestFirst = compareBy<WorkoutSet>({ it.date }, { it.order }, { it.id })

    /**
     * The ids of the sets of one exercise of [type] that carry the trophy. With weight and reps these are the
     * actual records that are not faded ([actualRecords]); every other type has the single best entry in its main
     * measure ([mainMeasure]), the earliest of tied ones. An exercise with no set that has a value above zero
     * has none. [sets] may be in any order.
     */
    fun recordSetIds(
        type: ExerciseType,
        sets: List<WorkoutSet>,
    ): Set<Long> =
        if (type == ExerciseType.WEIGHT_AND_REPS) {
            actualRecords(sets).filterNot { it.isFaded }.mapTo(mutableSetOf()) { it.set.id }
        } else {
            setOfNotNull(topSet(type, sets)?.id)
        }

    /**
     * The top set of one exercise's [sets]: the one with the best [mainMeasure] (the heaviest weight with weight, else
     * the most reps, else the longest distance, else the longest time), the earliest of tied ones; null when no set
     * has a value above zero. It is the set a one-line summary of a day names.
     */
    fun topSet(
        type: ExerciseType,
        sets: List<WorkoutSet>,
    ): WorkoutSet? =
        SetCounting
            .bests(sets)
            .filter { mainMeasure(type, it) > 0.0 }
            .sortedWith(compareByDescending<WorkoutSet> { mainMeasure(type, it) }.then(earliestFirst))
            .firstOrNull()

    /**
     * The value that decides the single best entry of a type other than weight and reps: the weight for types
     * with weight, otherwise the reps, otherwise the distance in metres, otherwise the time in seconds.
     */
    fun mainMeasure(
        type: ExerciseType,
        set: WorkoutSet,
    ): Double =
        when {
            type.hasWeight -> set.weightKg
            type.hasReps -> set.reps.toDouble()
            type.hasDistance -> set.distanceMetres
            else -> set.durationSeconds.toDouble()
        }

    /**
     * The actual records of a weight-and-reps exercise: for every rep count that was lifted with a weight above
     * zero, the heaviest set, the earliest of tied ones. Sets without weight or without reps (bodyweight work)
     * are not part of any record. Ordered by rep count, lowest first.
     */
    fun actualRecords(sets: List<WorkoutSet>): List<ActualRecord> {
        val lifted = SetCounting.bests(sets).filter { it.weightKg > 0.0 && it.reps > 0 }
        val best =
            lifted
                .groupBy { it.reps }
                .mapValues { (_, atReps) ->
                    atReps.sortedWith(compareByDescending<WorkoutSet> { it.weightKg }.then(earliestFirst)).first()
                }
        return best.entries.sortedBy { it.key }.map { (reps, set) ->
            ActualRecord(reps, set, isFaded = lifted.any { it.reps > reps && it.weightKg >= set.weightKg })
        }
    }

    /**
     * The estimated records of a weight-and-reps exercise, or null when no set counts. Only sets with a weight
     * and at most [repCap] reps count towards the best estimated 1RM (the earliest set of equal estimates is its
     * [EstimatedRecords.source]).
     */
    fun estimatedRecords(
        sets: List<WorkoutSet>,
        repCap: Int,
    ): EstimatedRecords? {
        val estimated =
            SetCounting.bests(sets).mapNotNull { set ->
                if (set.reps > repCap) null else OneRepMax.estimate(set.weightKg, set.reps)?.let { set to it }
            }
        val best =
            estimated
                .sortedWith(
                    compareByDescending<Pair<WorkoutSet, Double>> {
                        it.second.roundedTo(UnitConverter.STORED_DECIMALS)
                    }.thenBy(earliestFirst) { it.first },
                ).firstOrNull() ?: return null
        return EstimatedRecords(
            oneRepMaxKg = best.second,
            source = best.first,
            byReps =
                (1..OneRepMax.MAX_RECORD_REPS).map {
                    EstimatedRecord(
                        it,
                        OneRepMax.weightForReps(best.second, it),
                    )
                },
        )
    }

    /** The [sets] dated from [from] to [to], both included; a null bound leaves that side open. */
    fun inRange(
        sets: List<WorkoutSet>,
        from: LocalDate?,
        to: LocalDate?,
    ): List<WorkoutSet> = sets.filter { (from == null || it.date >= from) && (to == null || it.date <= to) }
}
