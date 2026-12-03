package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType

/**
 * The metrics an exercise's graph can plot (PRG-03), defined once. EXR-03 stores one of them per exercise as its
 * default graph; PRG-03 computes them (`GraphMetrics`, next to this) and shows the exercise's default first.
 *
 * The list is exactly the one of PRG-03: seven metrics for weight exercises and six for distance and time exercises.
 * A metric applies to an exercise type when the type records every value the metric is computed from ([needs]): an
 * estimated one-rep max needs weight and reps, a maximum weight only weight, a pace distance and time. So "Max weight"
 * is offered for every type with a weight and "Max time" for every type with a time, while "Estimated 1RM" is only
 * offered for weight and reps.
 *
 * [code] is what is stored for the metric. It never changes, also when a constant is renamed; a stored code this
 * version does not know (written by a newer one) reads as "no default graph" ([fromCode]).
 */
enum class GraphMetric(
    val code: String,
    val needs: Set<SetField>,
) {
    ESTIMATED_ONE_REP_MAX("estimated_1rm", setOf(SetField.WEIGHT, SetField.REPS)),
    MAX_WEIGHT("max_weight", setOf(SetField.WEIGHT)),
    WORKOUT_VOLUME("workout_volume", setOf(SetField.WEIGHT, SetField.REPS)),
    WORKOUT_REPS("workout_reps", setOf(SetField.REPS)),
    MAX_REPS("max_reps", setOf(SetField.REPS)),
    WEIGHT_FOR_REPS("weight_for_reps", setOf(SetField.WEIGHT, SetField.REPS)),
    REP_MAXES("rep_maxes", setOf(SetField.WEIGHT, SetField.REPS)),
    MAX_DISTANCE("max_distance", setOf(SetField.DISTANCE)),
    MAX_TIME("max_time", setOf(SetField.TIME)),
    MAX_SPEED("max_speed", setOf(SetField.DISTANCE, SetField.TIME)),
    MAX_PACE("max_pace", setOf(SetField.DISTANCE, SetField.TIME)),
    TOTAL_DISTANCE("total_distance", setOf(SetField.DISTANCE)),
    TOTAL_TIME("total_time", setOf(SetField.TIME)),
    ;

    /** Whether this metric can be computed for sets of [type]. */
    fun appliesTo(type: ExerciseType): Boolean = needs.all { it in fieldsOf(type) }

    companion object {
        /** The metrics that apply to [type], in the order they are offered (the order of this enum). */
        fun forType(type: ExerciseType): List<GraphMetric> = entries.filter { it.appliesTo(type) }

        /** The metric stored as [code], or null for null and for a code this version does not know. */
        fun fromCode(code: String?): GraphMetric? = entries.firstOrNull { it.code == code }

        /**
         * The default graph an exercise keeps when its type becomes [type]: [metric] if it applies to [type], else
         * none. A type change clears a default graph that no longer applies, in the same write.
         */
        fun keptFor(
            metric: GraphMetric?,
            type: ExerciseType,
        ): GraphMetric? = metric?.takeIf { it.appliesTo(type) }

        private fun fieldsOf(type: ExerciseType): Set<SetField> =
            buildSet {
                if (type.hasWeight) add(SetField.WEIGHT)
                if (type.hasReps) add(SetField.REPS)
                if (type.hasDistance) add(SetField.DISTANCE)
                if (type.hasTime) add(SetField.TIME)
            }
    }
}
