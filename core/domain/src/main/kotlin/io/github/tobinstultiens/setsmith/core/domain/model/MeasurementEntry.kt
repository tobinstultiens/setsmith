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

/**
 * A measurement with its most recent entry (latest date and time, then the one added last), or null when it has none.
 * For its goal (BDY-02) it also carries the entry before the latest ([previousEntry], null with fewer than two
 * entries) and the first entry ([firstEntry]: earliest date and time, then the one added first; the latest one when
 * there is only one).
 */
data class TrackedMeasurement(
    val measurement: Measurement,
    val latestEntry: MeasurementEntry?,
    val previousEntry: MeasurementEntry? = null,
    val firstEntry: MeasurementEntry? = latestEntry,
)
