package io.github.tobinstultiens.setsmith.core.domain.model

/** The values of a weight-and-reps entry before it is stored; weight in kilograms. */
data class SetValues(
    val weightKg: Double = 0.0,
    val reps: Int = 0,
) {
    companion object {
        val Empty = SetValues()
    }
}
