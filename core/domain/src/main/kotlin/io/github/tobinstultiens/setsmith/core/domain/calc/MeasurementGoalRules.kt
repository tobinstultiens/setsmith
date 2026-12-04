package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoalKind
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem

/**
 * What a measurement's goal (BDY-02) may be and how its value is entered and stored; documented in
 * `docs/calculations.md`, "Body tracker graphs and goals".
 */
object MeasurementGoalRules {
    /**
     * Whether [shown], typed in the measurement's shown unit, is a valid value for a specific-value goal: the same rule
     * as an entry's value, a finite number above zero.
     */
    fun isValidShownValue(shown: Double): Boolean = MeasurementRules.isValidEntryValue(shown)

    /** Whether [goal] may be stored: a specific value must be a finite number above zero; the other kinds always may. */
    fun isValid(goal: MeasurementGoal): Boolean =
        goal !is MeasurementGoal.SpecificValue || MeasurementRules.isValidEntryValue(goal.value)

    /**
     * The goal to store when the user chose [kind] and, for a specific value, typed [shown] in the shown unit of a
     * measurement of [unit] in [system]; null when [shown] is not a valid value for a specific-value goal. The value is
     * stored like an entry's ([MeasurementConversion.toStored]), and an unchanged value keeps the stored number of
     * [current] exactly ([MeasurementConversion.storedAfterEdit]), so opening and saving the goal changes nothing.
     * [shown] is ignored for the other kinds.
     */
    fun goalFrom(
        kind: MeasurementGoalKind,
        shown: Double,
        unit: MeasurementUnit,
        system: UnitSystem,
        current: MeasurementGoal = MeasurementGoal.None,
    ): MeasurementGoal? =
        when (kind) {
            MeasurementGoalKind.NONE -> {
                MeasurementGoal.None
            }

            MeasurementGoalKind.INCREASE -> {
                MeasurementGoal.Increase
            }

            MeasurementGoalKind.DECREASE -> {
                MeasurementGoal.Decrease
            }

            MeasurementGoalKind.SPECIFIC_VALUE -> {
                if (!isValidShownValue(shown)) {
                    null
                } else {
                    val original = (current as? MeasurementGoal.SpecificValue)?.value
                    MeasurementGoal.SpecificValue(MeasurementConversion.storedAfterEdit(original, shown, unit, system))
                }
            }
        }

    /** The value of a specific-value [goal] as the user sees it: in the shown unit, rounded to the shown precision. */
    fun shownValue(
        goal: MeasurementGoal.SpecificValue,
        unit: MeasurementUnit,
        system: UnitSystem,
    ): Double = MeasurementConversion.shownAtPrecision(goal.value, unit, system).toDouble()
}
