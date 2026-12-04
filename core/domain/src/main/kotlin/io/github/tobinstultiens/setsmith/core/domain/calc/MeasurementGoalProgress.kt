package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.math.BigDecimal

/** Which way a value moves, or has to move. */
enum class ValueDirection { UP, DOWN }

/**
 * The arrow next to the latest entry of a measurement with an increase or decrease goal: [direction] is the actual
 * change from the entry before it, [towardsGoal] whether that change goes the goal's way (green) or against it (red).
 */
data class GoalArrow(
    val direction: ValueDirection,
    val towardsGoal: Boolean,
)

/** How far the latest entry of a measurement is from its specific-value goal. */
sealed interface GoalRemaining {
    /** The goal is reached (see [MeasurementGoalProgress.remaining]). */
    data object Reached : GoalRemaining

    /** [amount] (in the shown unit, at the shown precision, above zero) still to go in [direction]. */
    data class ToGo(
        val amount: Double,
        val direction: ValueDirection,
    ) : GoalRemaining
}

/**
 * The entries of one measurement the goal rules look at: the [first] (earliest date and time, then the one added
 * first), the [latest] (latest date and time, then the one added last) and the one just before the latest
 * ([previous]). With one entry it is both [first] and [latest] and there is no [previous].
 */
data class GoalEntries(
    val first: MeasurementEntry?,
    val previous: MeasurementEntry?,
    val latest: MeasurementEntry?,
) {
    companion object {
        /** The order of entries in time: by date and time, and of two at the same time the one added first. */
        val oldestFirst: Comparator<MeasurementEntry> = compareBy({ it.dateTime }, { it.id })

        /** The goal entries of all of a measurement's [entries], in any order. */
        fun of(entries: List<MeasurementEntry>): GoalEntries {
            val sorted = entries.sortedWith(oldestFirst)
            return GoalEntries(sorted.firstOrNull(), sorted.getOrNull(sorted.lastIndex - 1), sorted.lastOrNull())
        }
    }
}

/**
 * The arrow and the remaining difference of a measurement's goal (BDY-02); documented in `docs/calculations.md`,
 * "Body tracker graphs and goals". Values are compared as the user sees them: converted to the shown unit and rounded
 * to the shown precision ([MeasurementConversion.shownAtPrecision]).
 */
object MeasurementGoalProgress {
    /**
     * The arrow of an increase or decrease [goal]: the latest entry compared with the one before it. Null for any other
     * goal, with fewer than two entries, or when the two are equal as shown.
     */
    fun arrow(
        goal: MeasurementGoal,
        entries: GoalEntries,
        unit: MeasurementUnit,
        system: UnitSystem,
    ): GoalArrow? {
        val wanted =
            when (goal) {
                MeasurementGoal.Increase -> ValueDirection.UP
                MeasurementGoal.Decrease -> ValueDirection.DOWN
                MeasurementGoal.None, is MeasurementGoal.SpecificValue -> null
            }
        val latest = entries.latest
        val previous = entries.previous
        val change =
            if (wanted == null || latest == null || previous == null) {
                0
            } else {
                shown(latest.value, unit, system).compareTo(shown(previous.value, unit, system))
            }
        val direction = if (change > 0) ValueDirection.UP else ValueDirection.DOWN
        return if (change == 0) null else GoalArrow(direction, towardsGoal = direction == wanted)
    }

    /**
     * How far the latest entry is from a specific-value [goal]; null for any other goal or without entries.
     *
     * The side the goal is approached from is its start value S ([MeasurementGoal.SpecificValue.start], the latest
     * entry when the goal was saved) or, when it has none (there was no entry then), the first entry, which was then
     * logged after the goal was set. S below the goal: reached while latest ≥ goal. S above: reached while latest ≤
     * goal. S at the goal: reached only while latest = goal. Otherwise the remaining difference is the distance from
     * the latest value to the goal, as shown, in the direction towards the goal; a value that passed the goal and came
     * back has that distance to go again.
     */
    fun remaining(
        goal: MeasurementGoal,
        entries: GoalEntries,
        unit: MeasurementUnit,
        system: UnitSystem,
    ): GoalRemaining? {
        val start = (goal as? MeasurementGoal.SpecificValue)?.let { it.start ?: entries.first?.value }
        val latest = entries.latest
        return if (goal !is MeasurementGoal.SpecificValue || start == null || latest == null) {
            null
        } else {
            remaining(
                target = shown(goal.value, unit, system),
                start = shown(start, unit, system),
                now = shown(latest.value, unit, system),
            )
        }
    }

    private fun remaining(
        target: BigDecimal,
        start: BigDecimal,
        now: BigDecimal,
    ): GoalRemaining {
        val side = start.compareTo(target)
        val reached =
            when {
                side < 0 -> now >= target
                side > 0 -> now <= target
                else -> now.compareTo(target) == 0
            }
        return if (reached) {
            GoalRemaining.Reached
        } else {
            GoalRemaining.ToGo(
                amount = (target - now).abs().toDouble(),
                direction = if (target > now) ValueDirection.UP else ValueDirection.DOWN,
            )
        }
    }

    private fun shown(
        stored: Double,
        unit: MeasurementUnit,
        system: UnitSystem,
    ): BigDecimal = MeasurementConversion.shownAtPrecision(stored, unit, system)
}
