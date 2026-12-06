package io.github.tobinstultiens.setsmith.shared

import io.github.tobinstultiens.setsmith.core.domain.calc.PlanSummary
import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedPlanRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem

/**
 * The plan of a routine exercise's sets as a routine's day view lists it under the exercise (EFF-04): one
 * [PlanSummary] per set in order, for an exercise of [type] whose weights are shown in [weightUnits].
 */
data class ExercisePlanUi(
    val type: ExerciseType,
    val weightUnits: UnitSystem,
    val sets: List<PlanSummary>,
)

/** The settings a day view's plan lines depend on: the app's unit system and "Track effort". */
data class PlanSettings(
    val appSystem: UnitSystem = UnitSystem.Default,
    val trackEffort: Boolean = false,
)

/**
 * The [ExercisePlanUi] of [exercise] with its predefined [sets], or null when none of them plans more than its values
 * (no range, no target effort shown, no drops): the day view then shows the exercise as before, with its set count.
 */
fun exercisePlanOf(
    exercise: Exercise,
    sets: List<PredefinedSet>,
    settings: PlanSettings,
): ExercisePlanUi? {
    val summaries = sets.map { PredefinedPlanRules.summary(it, exercise.type, settings.trackEffort) }
    if (summaries.none { it.range != null || it.effort != null || it.drops.isNotEmpty() }) return null
    return ExercisePlanUi(exercise.type, WeightUnitRules.resolve(exercise.weightUnit, settings.appSystem), summaries)
}
