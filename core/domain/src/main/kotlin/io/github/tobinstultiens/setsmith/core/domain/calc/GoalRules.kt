package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import kotlin.math.roundToLong

/** Where a goal stands; see [GoalRules.state]. */
enum class GoalState {
    /** The start date is still to come and the target is not reached. */
    NOT_STARTED,

    /** Inside its dates (or without them) and not reached yet. */
    IN_PROGRESS,

    /** The current value is at least the target; a reached goal stays reached after its end date. */
    REACHED,

    /** The end date has passed without the target being reached. */
    ENDED,
}

/** Why a goal's input cannot be stored, shown at the field it belongs to. */
enum class GoalError {
    /** The target is empty, zero or below. */
    TARGET_NOT_ABOVE_ZERO,

    /** The end date is before the start date. */
    END_BEFORE_START,
}

/**
 * How close a goal is, in the units it is shown in.
 *
 * @property current the current value as shown (null without one).
 * @property target the target as shown.
 * @property percent current divided by target as a whole percentage, rounded down, so it is 100 or more exactly when
 *   [isReached]; 0 without a current value. Not capped.
 * @property barFraction [percent]'s fraction for the progress bar, capped at 1.
 */
data class GoalProgress(
    val current: Double?,
    val target: Double,
    val percent: Int,
    val barFraction: Double,
    val isReached: Boolean,
    val state: GoalState,
)

/** Converts goal targets and values between the stored units and the units they are entered and shown in. */
object GoalUnits {
    /**
     * The distance unit the targets and values of a distance goal on an exercise are shown in: the unit of the
     * exercise's most recently logged set (latest date, then position, then id) in [exerciseSets], the unit the Track
     * tab offers first; for an exercise without sets the app's default ([DistanceUnit.defaultFor]).
     */
    fun distanceUnit(
        exerciseSets: List<WorkoutSet>,
        appSystem: UnitSystem,
    ): DistanceUnit =
        exerciseSets.maxWithOrNull(PersonalRecords.earliestFirst)?.distanceUnit
            ?: DistanceUnit.defaultFor(appSystem)

    /**
     * [stored] (kilograms, reps, metres or seconds by [measure]) as shown: a weight in [weightUnit] and a distance in
     * [distanceUnit], both with 2 decimals rounded half up (the screens' rule); reps and seconds as whole numbers.
     */
    fun toShown(
        stored: Double,
        measure: GoalMeasure,
        weightUnit: UnitSystem,
        distanceUnit: DistanceUnit,
    ): Double =
        when (measure) {
            GoalMeasure.WEIGHT -> UnitConverter.toDisplayWeight(stored, weightUnit)
            GoalMeasure.DISTANCE -> DistanceConversion.toDisplay(stored, distanceUnit)
            GoalMeasure.REPS, GoalMeasure.TIME -> stored.roundToLong().toDouble()
        }

    /**
     * The value to store for [shown], typed in the units of [toShown]: kilograms and metres to 4 decimals by the
     * entering rules ([UnitConverter.toStoredKilograms], [DistanceConversion.toStoredMetres]), so the typed number
     * comes back exactly; reps and seconds as whole numbers (rounded half up).
     */
    fun toStored(
        shown: Double,
        measure: GoalMeasure,
        weightUnit: UnitSystem,
        distanceUnit: DistanceUnit,
    ): Double =
        when (measure) {
            GoalMeasure.WEIGHT -> UnitConverter.toStoredKilograms(shown, weightUnit)
            GoalMeasure.DISTANCE -> DistanceConversion.toStoredMetres(shown, distanceUnit)
            GoalMeasure.REPS, GoalMeasure.TIME -> shown.roundToLong().toDouble()
        }
}

/**
 * The rules of exercise goals (PRG-07) besides the current value ([GoalValues]): validation, progress and state.
 * Documented in `docs/calculations.md`, "Exercise goals".
 */
object GoalRules {
    private const val PERCENT = 100

    /** The error of a target as stored (null while the field is empty): it must be above zero. */
    fun targetError(target: Double?): GoalError? =
        if (target == null || target <= 0.0) GoalError.TARGET_NOT_ABOVE_ZERO else null

    /** The error of the dates: the end may not be before the start; either may be left open. */
    fun datesError(
        start: LocalDate?,
        end: LocalDate?,
    ): GoalError? = if (start != null && end != null && end.isBefore(start)) GoalError.END_BEFORE_START else null

    /** Whether [goal] may be stored for an exercise of [exerciseType]: its type applies, and no field has an error. */
    fun isValid(
        goal: Goal,
        exerciseType: ExerciseType,
    ): Boolean =
        goal.type.appliesTo(exerciseType) && targetError(goal.target) == null &&
            datesError(goal.start, goal.end) == null

    /**
     * How close a goal with the dates [start] and [end] is on [today], from its current value and target as shown
     * ([GoalUnits.toShown]). It is compared as shown, so a goal whose current value and target show the same number is
     * reached: what the user sees decides, not a difference below the shown decimals.
     */
    fun progress(
        shownCurrent: Double?,
        shownTarget: Double,
        start: LocalDate?,
        end: LocalDate?,
        today: LocalDate,
    ): GoalProgress {
        val reached = shownCurrent != null && shownTarget > 0.0 && shownCurrent >= shownTarget
        val percent =
            if (shownCurrent == null || shownTarget <= 0.0) {
                0
            } else {
                BigDecimal
                    .valueOf(shownCurrent)
                    .multiply(BigDecimal.valueOf(PERCENT.toLong()))
                    .divide(BigDecimal.valueOf(shownTarget), 0, RoundingMode.FLOOR)
                    .toInt()
            }
        return GoalProgress(
            current = shownCurrent,
            target = shownTarget,
            percent = percent,
            barFraction = (percent.toDouble() / PERCENT).coerceIn(0.0, 1.0),
            isReached = reached,
            state = state(reached, start, end, today),
        )
    }

    /**
     * Where a goal stands on [today]: reached when [reached] (also after its end date: a reached goal stays reached),
     * otherwise not started while [start] is after today, ended once [end] is before today, and in progress between.
     */
    fun state(
        reached: Boolean,
        start: LocalDate?,
        end: LocalDate?,
        today: LocalDate,
    ): GoalState =
        when {
            reached -> GoalState.REACHED
            start != null && start.isAfter(today) -> GoalState.NOT_STARTED
            end != null && end.isBefore(today) -> GoalState.ENDED
            else -> GoalState.IN_PROGRESS
        }
}
