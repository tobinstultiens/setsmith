package io.github.tobinstultiens.setsmith.core.data.db

import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType

/**
 * The text stored for each goal type (PRG-07), written out like [StorageCodes] so renaming a constant cannot change
 * what is stored. Changing an existing code needs a migration.
 */
internal object GoalTypeCodes {
    fun of(type: GoalType): String =
        when (type) {
            GoalType.ESTIMATED_ONE_REP_MAX -> "ESTIMATED_ONE_REP_MAX"
            GoalType.MAX_WEIGHT -> "MAX_WEIGHT"
            GoalType.MAX_SET_VOLUME -> "MAX_SET_VOLUME"
            GoalType.WORKOUT_VOLUME -> "WORKOUT_VOLUME"
            GoalType.WORKOUT_REPS -> "WORKOUT_REPS"
            GoalType.MAX_WORKOUT_DISTANCE -> "MAX_WORKOUT_DISTANCE"
            GoalType.MAX_WORKOUT_TIME -> "MAX_WORKOUT_TIME"
        }

    /**
     * The goal type stored as [code], or null for a code this version does not know (a backup of a later version):
     * such a goal is left out of the list and left alone by every write, instead of failing the whole list.
     */
    fun typeOrNull(code: String): GoalType? = GoalType.entries.firstOrNull { of(it) == code }
}
