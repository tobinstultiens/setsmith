package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/**
 * The two maximums the set calculator (TLS-02) can be filled from, both over the whole history of an exercise
 * and in kilograms.
 */
object CalculatorMaximum {
    /**
     * The best estimated 1RM of [sets] counting only sets with at most [repCap] reps, as on the records screen
     * ([PersonalRecords.estimatedRecords]), or null when no set counts.
     */
    fun bestEstimatedOneRepMaxKg(
        sets: List<WorkoutSet>,
        repCap: Int,
    ): Double? = PersonalRecords.estimatedRecords(sets, repCap)?.oneRepMaxKg

    /**
     * The heaviest weight lifted: the largest weight of a set with a weight and reps (bodyweight sets and sets
     * without reps count for nothing, as in the records), or null when there is none.
     */
    fun heaviestWeightKg(sets: List<WorkoutSet>): Double? =
        PersonalRecords.actualRecords(sets).maxOfOrNull { it.set.weightKg }
}
