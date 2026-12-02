package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * Which values a set of an exercise records. Every type records one or two of
 * weight, reps, distance and time; the others stay zero on its sets.
 */
enum class ExerciseType(
    val hasWeight: Boolean = false,
    val hasReps: Boolean = false,
    val hasDistance: Boolean = false,
    val hasTime: Boolean = false,
) {
    WEIGHT_AND_REPS(hasWeight = true, hasReps = true),
    DISTANCE_AND_TIME(hasDistance = true, hasTime = true),
    WEIGHT_AND_DISTANCE(hasWeight = true, hasDistance = true),
    WEIGHT_AND_TIME(hasWeight = true, hasTime = true),
    REPS_AND_DISTANCE(hasReps = true, hasDistance = true),
    REPS_AND_TIME(hasReps = true, hasTime = true),
    WEIGHT(hasWeight = true),
    REPS(hasReps = true),
    DISTANCE(hasDistance = true),
    TIME(hasTime = true),
}
