package io.github.tobinstultiens.setsmith.core.domain.model

/** The kinds of goal a measurement can have (BDY-02), in the order they are offered. */
enum class MeasurementGoalKind {
    NONE,
    INCREASE,
    DECREASE,
    SPECIFIC_VALUE,
}

/**
 * The goal of a [Measurement] (BDY-02): none (the default), a direction the value should go, or a value to reach.
 * The rules are `MeasurementGoalRules` and `MeasurementGoalProgress`, documented in `docs/calculations.md`, "Body
 * tracker graphs and goals".
 */
sealed interface MeasurementGoal {
    val kind: MeasurementGoalKind

    data object None : MeasurementGoal {
        override val kind = MeasurementGoalKind.NONE
    }

    /** The value should go up. */
    data object Increase : MeasurementGoal {
        override val kind = MeasurementGoalKind.INCREASE
    }

    /** The value should go down. */
    data object Decrease : MeasurementGoal {
        override val kind = MeasurementGoalKind.DECREASE
    }

    /**
     * The value should reach [value], which is in the stored unit like [MeasurementEntry.value]: kilograms for
     * weights, centimetres for lengths, as entered otherwise.
     */
    data class SpecificValue(
        val value: Double,
    ) : MeasurementGoal {
        override val kind = MeasurementGoalKind.SPECIFIC_VALUE
    }
}
