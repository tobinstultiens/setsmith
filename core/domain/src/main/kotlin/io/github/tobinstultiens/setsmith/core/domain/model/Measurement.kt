package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * Something the body tracker records over time, such as body weight or the waist.
 *
 * @property id database id; 0 for a measurement that has not been stored yet.
 * @property unit the unit values are entered and shown in, which also decides how they are stored
 *   (see [MeasurementUnit]).
 * @property customUnit the unit text shown when [unit] is [MeasurementUnit.CUSTOM]; empty otherwise.
 * @property builtIn which built-in measurement this is, or null for one the user added.
 * @property isEnabled whether the body tracker lists it. Disabling keeps its entries.
 * @property position place in the user's order, lowest first.
 * @property goal the measurement's goal (BDY-02); [MeasurementGoal.None] unless the user set one.
 */
data class Measurement(
    val id: Long = 0,
    val name: String,
    val unit: MeasurementUnit,
    val customUnit: String = "",
    val builtIn: BuiltInMeasurement? = null,
    val isEnabled: Boolean = true,
    val position: Int = 0,
    val goal: MeasurementGoal = MeasurementGoal.None,
)
