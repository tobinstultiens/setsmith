package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * A planned rep range (EFF-01): from [min] to [max] reps, [max] above [min]. The same number twice, or no "to", is no
 * range but a single number, so [of] gives null for it; that number is then simply the set's reps.
 */
data class RepRange private constructor(
    val min: Int,
    val max: Int,
) {
    companion object {
        /** The range [min] to [max], or null when there is none: [max] missing or not above [min], or [min] below zero. */
        fun of(
            min: Int?,
            max: Int?,
        ): RepRange? {
            if (min == null || max == null) return null
            return if (min >= 0 && max > min) RepRange(min, max) else null
        }
    }
}

/**
 * What a routine planned for a logged set (EFF-01), copied from its predefined set when the routine day is logged
 * (`PredefinedSetRules.planOf`), so that a later change to the routine does not change a workout already logged: the
 * rep [range] and the target [effort]. The drops a routine plans are not part of it: they are planned drop sets under
 * the set (`PlannedSets`). A set that did not come from a routine has [None]. A copied set keeps its plan (and loses
 * its own effort).
 */
data class SetPlan(
    val range: RepRange? = null,
    val effort: Effort? = null,
) {
    /** Nothing is planned. */
    val isEmpty: Boolean get() = range == null && effort == null

    companion object {
        val None = SetPlan()
    }
}

/**
 * The plan of a predefined set of a routine (EFF-01) besides its values: the most reps of a range whose fewest reps
 * are the set's own reps ([repsMax]; null, or equal to the reps, is no range, and it is never below them), the target
 * [effort] and the planned [drops]. Validated and normalised by `PredefinedPlanRules.error` and `PredefinedPlanRules.normalized`.
 */
data class PredefinedSetPlan(
    val repsMax: Int? = null,
    val effort: Effort? = null,
    val drops: PlannedDrops = PlannedDrops.None,
) {
    val isEmpty: Boolean get() = repsMax == null && effort == null && drops.isEmpty

    companion object {
        val None = PredefinedSetPlan()
    }
}
