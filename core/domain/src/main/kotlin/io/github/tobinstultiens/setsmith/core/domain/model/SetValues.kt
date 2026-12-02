package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * The values of a set entry before it is stored, in canonical units: kilograms, metres (with the unit they were
 * entered in) and seconds. A field the user left empty is zero.
 */
data class SetValues(
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val distanceMetres: Double = 0.0,
    val distanceUnit: DistanceUnit = DistanceUnit.METRES,
    val durationSeconds: Long = 0,
) {
    /**
     * These values with everything [type] does not record reset to zero (and the distance unit to metres), so a
     * stored set never carries a value its exercise does not show.
     */
    fun forType(type: ExerciseType): SetValues =
        SetValues(
            weightKg = if (type.hasWeight) weightKg else 0.0,
            reps = if (type.hasReps) reps else 0,
            distanceMetres = if (type.hasDistance) distanceMetres else 0.0,
            distanceUnit = if (type.hasDistance) distanceUnit else DistanceUnit.METRES,
            durationSeconds = if (type.hasTime) durationSeconds else 0,
        )

    companion object {
        val Empty = SetValues()

        /** The values of a stored [set]. */
        fun of(set: WorkoutSet) =
            SetValues(set.weightKg, set.reps, set.distanceMetres, set.distanceUnit, set.durationSeconds)
    }
}
