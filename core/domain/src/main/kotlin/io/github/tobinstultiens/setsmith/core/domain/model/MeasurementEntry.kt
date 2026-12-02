package io.github.tobinstultiens.setsmith.core.domain.model

import java.time.LocalDateTime

/**
 * One recorded value of a [Measurement].
 *
 * @property id database id; 0 for an entry that has not been stored yet.
 * @property value in the stored unit: kilograms for weights, centimetres for lengths, as entered for
 *   percentages and custom units. `MeasurementConversion` converts it for display.
 * @property comment the entry's comment; empty when it has none.
 */
data class MeasurementEntry(
    val id: Long = 0,
    val measurementId: Long,
    val dateTime: LocalDateTime,
    val value: Double,
    val comment: String = "",
)

/** A measurement with its most recent entry (latest date and time), or null when it has none. */
data class TrackedMeasurement(
    val measurement: Measurement,
    val latestEntry: MeasurementEntry?,
)
