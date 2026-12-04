package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * The line above the value field of the entry screen: the measurement's last entry, [lastValue] in the shown unit at
 * the shown precision, how long ago it was recorded ([age]) and, while a valid value is typed, the [change] from it.
 */
data class EntryContext(
    val lastValue: Double,
    val age: EntryAge,
    val change: EntryChange?,
)

/** What the entry screen says about the entry before the one being entered; documented in `docs/calculations.md`. */
object EntryContextRules {
    private val byTime = compareBy<MeasurementEntry>({ it.dateTime }, { it.id })

    /**
     * The last entry before the one being entered at [dateTime] with id [editedId] (0 for a new entry, which counts as
     * added after all others): the latest of [entries] (of this measurement, in any order) that comes before it by date
     * and time, and of two at the same time by the order they were added. The entry being edited is never its own
     * last one. Null when there is none.
     */
    fun lastBefore(
        entries: List<MeasurementEntry>,
        dateTime: LocalDateTime,
        editedId: Long,
    ): MeasurementEntry? {
        val self =
            MeasurementEntry(
                id = if (editedId == 0L) Long.MAX_VALUE else editedId,
                measurementId = 0,
                dateTime = dateTime,
                value = 0.0,
            )
        return entries
            .filter { it.id != editedId && byTime.compare(it, self) < 0 }
            .maxWithOrNull(byTime)
    }

    /**
     * The context of the entry being entered at [dateTime] with id [editedId], whose value is [typedShown] in the shown
     * unit, among [entries] of the measurement; null when there is no earlier entry (the line is then absent).
     * [today] is the current date.
     */
    fun of(
        entries: List<MeasurementEntry>,
        dateTime: LocalDateTime,
        editedId: Long,
        typedShown: Double,
        today: LocalDate,
        measurement: MeasurementShown,
    ): EntryContext? =
        lastBefore(entries, dateTime, editedId)?.let { last ->
            EntryContext(
                lastValue =
                    MeasurementConversion
                        .shownAtPrecision(
                            last.value,
                            measurement.unit,
                            measurement.system,
                        ).toDouble(),
                age = EntryAgeRules.of(last.dateTime.toLocalDate(), today),
                change =
                    MeasurementChanges.typed(
                        last.value,
                        typedShown,
                        measurement.goal,
                        measurement.unit,
                        measurement.system,
                    ),
            )
        }
}

/** A measurement as the rules need it to show its values: its [goal], its [unit] and the app's unit [system]. */
data class MeasurementShown(
    val goal: MeasurementGoal,
    val unit: MeasurementUnit,
    val system: UnitSystem,
)
