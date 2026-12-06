package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/**
 * The record history of one rep count of a weight-and-reps exercise: every set that was the heaviest at exactly that
 * many reps at the time it was logged. The rule is in `docs/calculations.md`, "Record history".
 */
object RecordHistory {
    /**
     * The sets of [sets] with exactly [reps] repetitions that were heavier than every earlier set with exactly
     * [reps] repetitions, newest first. "Earlier" is the order the sets were logged in: by date, then position within
     * the day, then id ([PersonalRecords.earliestFirst]); [sets] may come in any order. A set that only equals the
     * weight of an earlier one is not a new record. Weights are compared at the stored 4 decimals, as ties are
     * everywhere else. Sets of other rep counts, and sets without a weight, are ignored. Only weight-and-reps
     * exercises have a history: any other [type] gives an empty list, as does a [reps] below 1.
     *
     * It is deliberately "exactly [reps] reps": a record that a heavier set at more reps has made less meaningful
     * (faded, see [PersonalRecords.actualRecords]) is still part of its own rep count's history.
     */
    fun of(
        type: ExerciseType,
        sets: List<WorkoutSet>,
        reps: Int,
    ): List<WorkoutSet> {
        if (type != ExerciseType.WEIGHT_AND_REPS || reps < 1) return emptyList()
        var heaviest = 0.0
        val records = mutableListOf<WorkoutSet>()
        val candidates = SetCounting.bests(sets).filter { it.reps == reps && it.weightKg > 0.0 }
        for (set in candidates.sortedWith(PersonalRecords.earliestFirst)) {
            val weight = set.weightKg.roundedTo(UnitConverter.STORED_DECIMALS)
            if (weight > heaviest) {
                records += set
                heaviest = weight
            }
        }
        return records.asReversed()
    }
}
