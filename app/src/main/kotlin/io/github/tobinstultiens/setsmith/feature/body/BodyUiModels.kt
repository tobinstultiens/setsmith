package io.github.tobinstultiens.setsmith.feature.body

import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementConversion
import io.github.tobinstultiens.setsmith.core.domain.model.Measurement
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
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

/** One entry as the history and the tracker show it; [value] is already in the shown unit. */
data class EntryRow(
    val id: Long,
    val value: Double,
    val dateTime: LocalDateTime,
    val comment: String,
)

internal fun Measurement.shownUnit(system: UnitSystem) =
    ShownUnit(MeasurementConversion.shownUnit(unit, system), customUnit)

internal fun MeasurementEntry.toRow(
    measurement: Measurement,
    system: UnitSystem,
) = EntryRow(
    id = id,
    value = MeasurementConversion.toShown(value, measurement.unit, system),
    dateTime = dateTime,
    comment = comment,
)
