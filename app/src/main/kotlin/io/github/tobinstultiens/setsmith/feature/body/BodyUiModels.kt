package io.github.tobinstultiens.setsmith.feature.body

import io.github.tobinstultiens.setsmith.core.domain.calc.EntryChange
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalArrow
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEntries
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalRemaining
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementConversion
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementGoalProgress
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementGoalRules
import io.github.tobinstultiens.setsmith.core.domain.model.Measurement
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoalKind
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.time.LocalDateTime

/**
 * The unit a screen shows next to a value: always a concrete unit (never a system unit), and for
 * [MeasurementUnit.CUSTOM] the user's own text.
 */
data class ShownUnit(
    val unit: MeasurementUnit,
    val customText: String = "",
)

/**
 * One entry as the history and the tracker show it; [value] is already in the shown unit. [change] is its change from
 * the measurement's previous entry (null for the first, or where a screen does not show it).
 */
data class EntryRow(
    val id: Long,
    val value: Double,
    val dateTime: LocalDateTime,
    val comment: String,
    val change: EntryChange? = null,
)

internal fun Measurement.shownUnit(system: UnitSystem) =
    ShownUnit(MeasurementConversion.shownUnit(unit, system), customUnit)

internal fun MeasurementEntry.toRow(
    measurement: Measurement,
    system: UnitSystem,
    change: EntryChange? = null,
) = EntryRow(
    id = id,
    value = MeasurementConversion.toShown(value, measurement.unit, system),
    dateTime = dateTime,
    comment = comment,
    change = change,
)

/**
 * A measurement's goal as the screens show it (BDY-02): its [kind] and, for a specific value, the [value] in the shown
 * unit at the shown precision.
 */
data class GoalSummary(
    val kind: MeasurementGoalKind = MeasurementGoalKind.NONE,
    val value: Double? = null,
)

/**
 * Where a measurement stands against its goal: the [arrow] of an increase or decrease goal and the [remaining]
 * difference to a specific value, each null when it does not apply. Both come from `MeasurementGoalProgress`.
 */
data class GoalStatus(
    val arrow: GoalArrow? = null,
    val remaining: GoalRemaining? = null,
)

internal fun Measurement.goalSummary(system: UnitSystem): GoalSummary =
    when (val goal = goal) {
        is MeasurementGoal.SpecificValue -> GoalSummary(goal.kind, MeasurementGoalRules.shownValue(goal, unit, system))
        else -> GoalSummary(goal.kind)
    }

internal fun Measurement.goalStatus(
    entries: GoalEntries,
    system: UnitSystem,
) = GoalStatus(
    arrow = MeasurementGoalProgress.arrow(goal, entries, unit, system),
    remaining = MeasurementGoalProgress.remaining(goal, entries, unit, system),
)
