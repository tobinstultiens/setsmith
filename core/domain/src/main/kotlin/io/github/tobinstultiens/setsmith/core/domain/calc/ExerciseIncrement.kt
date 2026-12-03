package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem

/** Why a typed weight increment of an exercise is refused. */
enum class IncrementError {
    /** Zero, or not a number: the increment must be above zero, as the app's increment setting must. */
    NOT_ABOVE_ZERO,
}

/**
 * An exercise's own weight increment (EXR-03): the step of the weight plus and minus buttons for that exercise,
 * overriding the app's increment of the unit its weights are shown in. It is optional; without one the exercise
 * steps by the app's increment.
 *
 * It is a weight like any other: entered and shown in the exercise's resolved weight unit
 * ([WeightUnitRules.resolve]) and stored in kilograms by the storing rule ([UnitConverter.toStoredKilograms]), so
 * 2.5 lb is stored as 1.134 kg and shown as 2.5 lb again. The limits are those of the app's increment: above zero,
 * and at most two decimals as typed (the field accepts no more).
 */
object ExerciseIncrement {
    /**
     * The step of the weight stepper of an exercise whose own increment is [exerciseIncrementKg] (null when it has
     * none) and whose weights are shown in [unit]: its own increment shown in [unit], else [appIncrement], the app's
     * increment for [unit]. Every stepper that steps a weight of a known exercise uses this.
     */
    fun resolve(
        exerciseIncrementKg: Double?,
        unit: UnitSystem,
        appIncrement: Double,
    ): Double =
        exerciseIncrementKg
            ?.let { UnitConverter.toDisplayWeight(it, unit) }
            // A tiny increment converted to the other unit could round to nothing; it must still step.
            ?.takeIf { it > 0.0 }
            ?: appIncrement

    /** What is wrong with the typed increment [number] (null: the field is empty, meaning the app's increment). */
    fun error(number: Double?): IncrementError? =
        if (number == null || (number > 0.0 && number.isFinite())) null else IncrementError.NOT_ABOVE_ZERO

    /**
     * The kilograms to store for an exercise's increment when it is saved from the editor.
     *
     * - If the user typed an increment ([typedEdited]), [typed] is read in the unit the exercise has after saving
     *   ([to]), like any weight typed in that unit; null (an empty field) means no own increment.
     * - Otherwise the stored increment [storedKg] is kept and treated like the logged weights when the unit changes
     *   from [from] to [to] ([afterUnitChange]).
     */
    fun toStored(
        storedKg: Double?,
        typed: Double?,
        typedEdited: Boolean,
        from: UnitSystem,
        to: UnitSystem,
        mode: WeightUnitChangeMode,
    ): Double? =
        if (typedEdited) {
            typed?.let { UnitConverter.toStoredKilograms(it, to) }
        } else {
            storedKg?.let { afterUnitChange(it, from, to, mode) }
        }

    /**
     * What a stored increment of [kilograms] becomes when the exercise's weights change from being shown in [from]
     * to [to], by the same reasoning as its logged weights ([WeightUnitChangeMode]): converting keeps the kilograms,
     * so 2.5 kg is then shown as 5.51 lb; keeping the numbers keeps the number, so 2.5 kg becomes 2.5 lb
     * ([WeightUnitRules.keptNumberKilograms]).
     */
    fun afterUnitChange(
        kilograms: Double,
        from: UnitSystem,
        to: UnitSystem,
        mode: WeightUnitChangeMode,
    ): Double =
        when (mode) {
            WeightUnitChangeMode.CONVERT -> kilograms
            WeightUnitChangeMode.KEEP_NUMBERS -> WeightUnitRules.keptNumberKilograms(kilograms, from, to)
        }
}
