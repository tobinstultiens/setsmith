package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.math.BigDecimal

/** What a change means for the measurement's goal: it goes the goal's way, against it, or the goal does not say. */
enum class GoalEffect { TOWARDS, AWAY, NEUTRAL }

/**
 * The change of a measurement's value from one entry to the next, as the user sees it.
 *
 * @property direction which way the value moved; null when it did not move as shown ("no change").
 * @property amount how far, always zero or above, in the shown unit at the shown precision.
 * @property effect against the goal; [GoalEffect.NEUTRAL] without one, and for no change.
 */
data class EntryChange(
    val direction: ValueDirection?,
    val amount: Double,
    val effect: GoalEffect,
)

/**
 * The change from an entry to the next one of the same measurement (issue 97), used by every screen that shows one;
 * documented in `docs/calculations.md`, "Body tracker: change per entry". Values are compared as the user sees them
 * ([MeasurementConversion.shownAtPrecision]), as the goal arrow does, so two values that look the same are "no change".
 */
object MeasurementChanges {
    /**
     * The change from [previous] to [current] (both stored values) of a measurement with [goal]; null without a
     * previous value (the first entry).
     *
     * Against an increase goal a rise is [GoalEffect.TOWARDS] and a fall [GoalEffect.AWAY]; against a decrease goal the
     * reverse. Against a specific-value goal a change that ends closer to the value (shown distance, from either side)
     * is towards it and one that ends further away is away from it; a change that ends as far from it as it began
     * (jumping over it by the same distance) is neutral. Without a goal, or without a change, it is neutral.
     */
    fun between(
        previous: Double?,
        current: Double,
        goal: MeasurementGoal,
        unit: MeasurementUnit,
        system: UnitSystem,
    ): EntryChange? =
        previous?.let {
            change(shown(it, unit, system), shown(current, unit, system), goal, unit, system)
        }

    /**
     * The change of the latest entry from the one before it, as the body tracker's list shows it (UI-10): the
     * [GoalEntries.previous] to the [GoalEntries.latest], with the same rule as [between], so a row of the list and the
     * history agree on whether it went towards the goal. Null with fewer than two entries.
     */
    fun latest(
        entries: GoalEntries,
        goal: MeasurementGoal,
        unit: MeasurementUnit,
        system: UnitSystem,
    ): EntryChange? = entries.latest?.let { between(entries.previous?.value, it.value, goal, unit, system) }

    /**
     * The change per entry id for all of one measurement's [entries], in any order: each entry against the one before
     * it by date and time (of two at the same time, the one added first comes first). The first entry has none, so it
     * is not in the map; several entries on one day each compare with the entry before them, not with the day before.
     */
    fun perEntry(
        entries: List<MeasurementEntry>,
        goal: MeasurementGoal,
        unit: MeasurementUnit,
        system: UnitSystem,
    ): Map<Long, EntryChange> =
        entries
            .sortedWith(GoalEntries.oldestFirst)
            .zipWithNext()
            .associate { (before, entry) ->
                entry.id to
                    change(shown(before.value, unit, system), shown(entry.value, unit, system), goal, unit, system)
            }

    /**
     * The change from [last] (a stored value) to a value being typed, [typedShown] in the shown unit; null when
     * [last] is null or the typed value is not a valid entry value ([MeasurementRules.isValidEntryValue]).
     */
    fun typed(
        last: Double?,
        typedShown: Double,
        goal: MeasurementGoal,
        unit: MeasurementUnit,
        system: UnitSystem,
    ): EntryChange? =
        if (last == null || !MeasurementRules.isValidEntryValue(typedShown)) {
            null
        } else {
            between(last, MeasurementConversion.toStored(typedShown, unit, system), goal, unit, system)
        }

    private fun change(
        before: BigDecimal,
        after: BigDecimal,
        goal: MeasurementGoal,
        unit: MeasurementUnit,
        system: UnitSystem,
    ): EntryChange {
        val order = after.compareTo(before)
        val direction =
            when {
                order > 0 -> ValueDirection.UP
                order < 0 -> ValueDirection.DOWN
                else -> null
            }
        val effect = effect(direction, before, after, goal, shown(goal, unit, system))
        return EntryChange(direction, (after - before).abs().toDouble(), effect)
    }

    private fun effect(
        direction: ValueDirection?,
        before: BigDecimal,
        after: BigDecimal,
        goal: MeasurementGoal,
        target: BigDecimal?,
    ): GoalEffect =
        when {
            direction == null -> {
                GoalEffect.NEUTRAL
            }

            goal is MeasurementGoal.Increase -> {
                if (direction == ValueDirection.UP) GoalEffect.TOWARDS else GoalEffect.AWAY
            }

            goal is MeasurementGoal.Decrease -> {
                if (direction == ValueDirection.DOWN) GoalEffect.TOWARDS else GoalEffect.AWAY
            }

            target != null -> {
                val closer = (after - target).abs().compareTo((before - target).abs())
                when {
                    closer < 0 -> GoalEffect.TOWARDS
                    closer > 0 -> GoalEffect.AWAY
                    else -> GoalEffect.NEUTRAL
                }
            }

            else -> {
                GoalEffect.NEUTRAL
            }
        }

    /** The value of a specific-value [goal] as shown; null for any other goal. */
    private fun shown(
        goal: MeasurementGoal,
        unit: MeasurementUnit,
        system: UnitSystem,
    ): BigDecimal? = (goal as? MeasurementGoal.SpecificValue)?.let { shown(it.value, unit, system) }

    private fun shown(
        stored: Double,
        unit: MeasurementUnit,
        system: UnitSystem,
    ): BigDecimal = MeasurementConversion.shownAtPrecision(stored, unit, system)
}
