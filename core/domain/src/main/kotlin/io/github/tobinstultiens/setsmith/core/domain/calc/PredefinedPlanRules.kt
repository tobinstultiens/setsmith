package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedDrops
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.domain.model.SetPlan

/** Why a predefined set's plan is refused ([PredefinedPlanRules.error]). */
enum class PlanError {
    /** A most-reps value without fixed reps: a range needs its fewest reps. */
    RANGE_WITHOUT_REPS,

    /** The most reps are below the reps. */
    RANGE_BELOW_REPS,
}

/**
 * The plan of a predefined set besides its values (EFF-01): a rep range, a target effort and planned drops;
 * `docs/calculations.md`, "Predefined sets in routines". The range is the set's reps ("from") and
 * [PredefinedSetPlan.repsMax] ("to"); the same number twice, or no "to", is no range.
 */
object PredefinedPlanRules {
    /** The rep range of a predefined set with [values] and [plan], or null when it has none. */
    fun range(
        values: PredefinedSetValues,
        plan: PredefinedSetPlan,
    ): RepRange? = RepRange.of(values.reps, plan.repsMax)

    /** Why [plan] cannot go with [values], or null when it can. Equal reps and most reps is allowed: no range. */
    fun error(
        values: PredefinedSetValues,
        plan: PredefinedSetPlan,
    ): PlanError? {
        val max = plan.repsMax ?: return null
        val reps = values.reps
        return when {
            reps == null -> PlanError.RANGE_WITHOUT_REPS
            max < reps -> PlanError.RANGE_BELOW_REPS
            else -> null
        }
    }

    /**
     * [plan] as it is stored with [values] for an exercise of [type]: a most-reps value that makes no range (equal to
     * the reps, or without reps) is dropped, the range only for a type with reps, the drops only for a type with a
     * weight. The target effort stays for every type.
     */
    fun normalized(
        values: PredefinedSetValues,
        plan: PredefinedSetPlan,
        type: ExerciseType,
    ): PredefinedSetPlan =
        PredefinedSetPlan(
            repsMax = plan.repsMax.takeIf { type.hasReps && range(values, plan) != null },
            effort = plan.effort,
            drops = if (type.hasWeight) plan.drops else PlannedDrops.None,
        )

    /**
     * [plan] after the set's values became [values]: a range whose fewest reps are now blank, or reach its most reps,
     * ends (the most reps are cleared); the rest stays.
     */
    fun afterValues(
        values: PredefinedSetValues,
        plan: PredefinedSetPlan,
    ): PredefinedSetPlan = if (range(values, plan) == null) plan.copy(repsMax = null) else plan

    /**
     * [plan] after the exercise's type changed from [from] to [to], by the rule for predefined sets
     * ([TypeChangeRules.removedFields]): without reps the range goes, without a weight the planned drops go.
     */
    fun afterTypeChange(
        plan: PredefinedSetPlan,
        from: ExerciseType,
        to: ExerciseType,
    ): PredefinedSetPlan {
        val removed = TypeChangeRules.removedFields(from, to).toSet()
        return plan.copy(
            repsMax = plan.repsMax.takeUnless { SetField.REPS in removed },
            drops = if (SetField.WEIGHT in removed) PlannedDrops.None else plan.drops,
        )
    }

    /**
     * What a logged set copies from the predefined set [set] of an exercise of [type] when the routine day is logged
     * (EFF-01): its rep range and target effort. The planned drops become planned drop sets ([PlannedSets]).
     */
    fun planOf(
        set: PredefinedSet,
        type: ExerciseType,
    ): SetPlan =
        SetPlan(
            range = range(set.values, set.plan).takeIf { type.hasReps },
            effort = set.plan.effort,
        )

    /**
     * "Use for all sets" (EFF-04): [target] with the reps (the range's "from"), the range's "to" and the target effort
     * of [source]; its other values and its planned drops stay.
     */
    fun withRangeAndEffortOf(
        target: PredefinedSet,
        source: PredefinedSet,
    ): PredefinedSet =
        target.copy(
            values = target.values.copy(reps = source.values.reps),
            plan = target.plan.copy(repsMax = source.plan.repsMax, effort = source.plan.effort),
        )
}
