package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit

/** What the body tracker accepts and how its order changes. */
object MeasurementRules {
    /** An entry's value must be a finite number above zero. */
    fun isValidEntryValue(value: Double): Boolean = value.isFinite() && value > 0.0

    /**
     * A measurement the user adds needs a name, a unit the user may choose
     * ([MeasurementUnit.customChoices]) and, for a custom unit, the unit's text.
     */
    fun isValidNewMeasurement(
        name: String,
        unit: MeasurementUnit,
        customUnit: String,
    ): Boolean =
        name.isNotBlank() &&
            unit in MeasurementUnit.customChoices &&
            (unit != MeasurementUnit.CUSTOM || customUnit.isNotBlank())

    /**
     * [order] (measurement ids, first to last) with [id] moved [by] places: negative towards the
     * start, positive towards the end, stopping at either end. Unknown ids leave the order as it is.
     */
    fun move(
        order: List<Long>,
        id: Long,
        by: Int,
    ): List<Long> {
        val from = order.indexOf(id)
        if (from < 0) return order
        val to = (from + by).coerceIn(0, order.lastIndex)
        return order.toMutableList().apply { add(to, removeAt(from)) }
    }
}
