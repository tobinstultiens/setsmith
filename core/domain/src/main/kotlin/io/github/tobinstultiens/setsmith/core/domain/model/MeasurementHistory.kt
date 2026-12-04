package io.github.tobinstultiens.setsmith.core.domain.model

import java.time.LocalDate

/**
 * An entry of the combined history with the stored value of the entry before it: the previous entry of the same
 * measurement by date and time (of two at the same time, the one added first comes first); null for the first entry.
 */
data class HistoryEntry(
    val entry: MeasurementEntry,
    val previousValue: Double?,
)

/** Which entries the combined history lists: those of [measurementId] and those dated [date]; null means all. */
data class HistoryFilter(
    val measurementId: Long? = null,
    val date: LocalDate? = null,
)
