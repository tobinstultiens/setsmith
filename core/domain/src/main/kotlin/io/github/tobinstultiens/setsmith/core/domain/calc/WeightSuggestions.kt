package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem

/** Why a weight is suggested ([WeightSuggestions.suggest]). */
enum class SuggestionReason {
    /** Every set of the last workout reached the top of the range: one step up. */
    TOP_REACHED,

    /** A set of the last workout stayed below the bottom of the range: one step down. */
    BELOW_BOTTOM,
}

/**
 * A suggested weight for the set being logged (EFF-05): [weight] in the exercise's unit (the unit it was worked out in),
 * and why: [reason] with [reps], the top of the range for [SuggestionReason.TOP_REACHED] ("every set reached 12 reps")
 * and the bottom for [SuggestionReason.BELOW_BOTTOM] ("a set stayed below 8 reps").
 */
data class WeightSuggestion(
    val weight: Double,
    val reason: SuggestionReason,
    val reps: Int,
)

/**
 * "Suggest the next weight" (EFF-05): `docs/calculations.md`, "Suggesting the next weight". The owner's "Reps only"
 * rule: it looks at the reps of the last workout against the rep range planned for the set being logged, and at
 * nothing else; effort plays no part.
 */
object WeightSuggestions {
    /**
     * The weight suggested for set [setNumber] (counted from 1 among the exercise's sets of the day without drops) whose
     * routine planned [bottom] to [top] reps (a single number is [bottom] = [top]), from [previousWorkout]: the sets of
     * the exercise's most recent workout before the day being logged, in their order. Drops and planned sets in it are
     * left out (a planned set was never done, and a drop is no set of its own), so set *n* is the *n*-th set that
     * counts.
     *
     * When every one of those sets has at least [top] reps, it is set *n*'s weight plus one step; when any of them has
     * fewer than [bottom] reps, that weight minus one step, never below zero. Otherwise there is none, nor without an
     * earlier workout, without a set *n* in it, or with a range whose [top] is below its [bottom].
     *
     * The step is the exercise's own weight step [exerciseStepKg] when it has one, else [appStep], the app's step for
     * [unit] ([ExerciseIncrement.resolve]); the weight is worked out and returned in [unit], the exercise's unit, to two
     * decimals.
     */
    fun suggest(
        bottom: Int,
        top: Int,
        setNumber: Int,
        previousWorkout: List<WorkoutSet>,
        unit: UnitSystem,
        exerciseStepKg: Double?,
        appStep: Double,
    ): WeightSuggestion? {
        val counted = previousWorkout.filter { !it.isDrop && !it.isPlanned }
        val base = counted.getOrNull(setNumber - 1)
        val reason =
            when {
                top < bottom || base == null -> null
                counted.all { it.reps >= top } -> SuggestionReason.TOP_REACHED
                counted.any { it.reps < bottom } -> SuggestionReason.BELOW_BOTTOM
                else -> null
            }
        if (reason == null || base == null) return null
        val step = ExerciseIncrement.resolve(exerciseStepKg, unit, appStep)
        val reps = if (reason == SuggestionReason.TOP_REACHED) top else bottom
        return WeightSuggestion(stepped(UnitConverter.toDisplayWeight(base.weightKg, unit), step, reason), reason, reps)
    }

    /** [weight] one [step] up or down by [reason], never below zero, to the two decimals a weight is shown with. */
    private fun stepped(
        weight: Double,
        step: Double,
        reason: SuggestionReason,
    ): Double =
        when (reason) {
            SuggestionReason.TOP_REACHED -> weight + step
            SuggestionReason.BELOW_BOTTOM -> (weight - step).coerceAtLeast(0.0)
        }.roundedTo(UnitConverter.DISPLAY_DECIMALS)
}
