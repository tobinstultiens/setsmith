package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType

/** What a goal's target and current value measure, and so which unit they are entered and shown in. */
enum class GoalMeasure {
    /** Kilograms, shown in the exercise's weight unit (also for volumes, which are kilograms times reps). */
    WEIGHT,

    /** Whole repetitions. */
    REPS,

    /** Metres, shown in the goal's distance unit ([GoalUnits.distanceUnit]). */
    DISTANCE,

    /** Whole seconds, shown as hours, minutes and seconds. */
    TIME,
}

/**
 * The kinds of exercise goal (PRG-07). Every goal means "reach at least the target"; its current value is computed
 * from the sets inside the goal's dates ([GoalValues]), never stored.
 *
 * A goal type is either about **one set** ([isPerWorkout] false: the best set) or about **one workout** ([isPerWorkout]
 * true: the best day, a day's total of the exercise's sets). Which types an exercise can have depends on what its type
 * records ([appliesTo], [forType]), each type needing the values it is made of, as the graph metrics do
 * (`GraphMetric.needs`): every type with a weight gets "max weight"; weight and reps also get estimated 1RM, max set
 * volume and workout volume; every type with reps gets "workout reps", a type with a distance "max workout distance"
 * and a type with a time "max workout time". So every exercise type has at least one goal type. Documented in
 * `docs/calculations.md`, "Exercise goals".
 */
enum class GoalType(
    val measure: GoalMeasure,
    val isPerWorkout: Boolean,
) {
    /** The best estimated one-rep max of one set, by the rules of the personal records (rep cap included). */
    ESTIMATED_ONE_REP_MAX(GoalMeasure.WEIGHT, isPerWorkout = false),

    /** The heaviest weight of one set; for a type that records reps, of a set with at least one rep. */
    MAX_WEIGHT(GoalMeasure.WEIGHT, isPerWorkout = false),

    /** The largest weight times reps of one set. */
    MAX_SET_VOLUME(GoalMeasure.WEIGHT, isPerWorkout = false),

    /** The largest sum of weight times reps of one day. */
    WORKOUT_VOLUME(GoalMeasure.WEIGHT, isPerWorkout = true),

    /** The largest sum of reps of one day. */
    WORKOUT_REPS(GoalMeasure.REPS, isPerWorkout = true),

    /** The longest total distance of one day. */
    MAX_WORKOUT_DISTANCE(GoalMeasure.DISTANCE, isPerWorkout = true),

    /** The longest total time of one day. */
    MAX_WORKOUT_TIME(GoalMeasure.TIME, isPerWorkout = true),
    ;

    /** Whether an exercise of [type] can have a goal of this type. */
    fun appliesTo(type: ExerciseType): Boolean =
        when (this) {
            ESTIMATED_ONE_REP_MAX, MAX_SET_VOLUME, WORKOUT_VOLUME -> type.hasWeight && type.hasReps
            MAX_WEIGHT -> type.hasWeight
            WORKOUT_REPS -> type.hasReps
            MAX_WORKOUT_DISTANCE -> type.hasDistance
            MAX_WORKOUT_TIME -> type.hasTime
        }

    companion object {
        /** The goal types an exercise of [type] can have, in the order they are offered; never empty. */
        fun forType(type: ExerciseType): List<GoalType> = entries.filter { it.appliesTo(type) }
    }
}
