package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DropPercents
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.math.BigDecimal

/**
 * The weight of a drop (EFF-01); `docs/calculations.md`, "Drop sets and chains". It is worked out on the number the
 * user sees, in the exercise's weight unit, like the calculators, and only the result is converted to kilograms.
 */
object DropWeight {
    private val HUNDRED = BigDecimal.valueOf(100)
    private val TWO = BigDecimal.valueOf(2)

    /**
     * The kilograms to store for a drop to [percent] of a set of [parentKg] (stored kilograms), for an exercise whose
     * weights are shown in [unit] ([WeightUnitRules.resolve]) and step by [step] in that unit
     * ([ExerciseIncrement.resolve]):
     *
     * 1. the parent's weight as shown ([UnitConverter.toDisplayWeight]) times the percentage;
     * 2. rounded to the nearest multiple of [step], a tie rounding down (exact decimal arithmetic);
     * 3. one step below the parent's weight when that would reach the parent's weight;
     * 4. never below zero;
     * 5. stored by the entering rule ([UnitConverter.toStoredKilograms]), so the drop shows exactly that number.
     *
     * 70% of 60 kg with steps of 2.5 kg is 42 → 42.5; 50% of 45 kg is 22.5 kg; 95% of 2.5 kg with steps of 2.5 is 0.
     */
    fun kilograms(
        parentKg: Double,
        percent: Int,
        step: Double,
        unit: UnitSystem,
    ): Double {
        require(DropPercents.isValid(percent)) { "A drop goes to 5 to 95 percent, not $percent" }
        require(step > 0.0) { "The weight step must be above zero, not $step" }
        val parent = BigDecimal.valueOf(UnitConverter.toDisplayWeight(parentKg, unit))
        val stepSize = BigDecimal.valueOf(step)
        // Dividing by 100 always ends, so the target is exact.
        val target = parent.multiply(BigDecimal.valueOf(percent.toLong())).divide(HUNDRED)
        val whole = target.divideToIntegralValue(stepSize)
        val rest = target.subtract(whole.multiply(stepSize))
        val nearest = (if (rest.multiply(TWO) > stepSize) whole.add(BigDecimal.ONE) else whole).multiply(stepSize)
        val belowParent = if (nearest >= parent) parent.subtract(stepSize) else nearest
        return UnitConverter.toStoredKilograms(belowParent.max(BigDecimal.ZERO).toDouble(), unit)
    }

    /**
     * The drop weight rule of [exercise] ([kilograms] with its unit and step): its weights are shown in its resolved
     * unit under [appSystem], and step by its own increment, else [appIncrement] (the app's increment for that unit).
     */
    fun ruleFor(
        exercise: Exercise,
        appSystem: UnitSystem,
        appIncrement: Double,
    ): DropWeightRule {
        val unit = WeightUnitRules.resolve(exercise.weightUnit, appSystem)
        val step = ExerciseIncrement.resolve(exercise.weightIncrementKg, unit, appIncrement)
        return DropWeightRule { parentKg, percent -> kilograms(parentKg, percent, step, unit) }
    }
}
