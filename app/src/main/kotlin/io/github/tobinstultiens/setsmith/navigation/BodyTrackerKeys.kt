package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/*
 * Keys of the body tracker's screens below BodyTrackerKey, the screen the home menu opens.
 */

/** All measurements, to enable, disable, reorder and add them. */
@Serializable
data object ManageMeasurementsKey : NavKey

/** The entries of one measurement, newest first. */
@Serializable
data class MeasurementHistoryKey(
    val measurementId: Long,
) : NavKey

/** Adds an entry to a measurement, or changes the entry [entryId] when it is not [NEW_ENTRY]. */
@Serializable
data class MeasurementEntryKey(
    val measurementId: Long,
    val entryId: Long = NEW_ENTRY,
) : NavKey {
    companion object {
        const val NEW_ENTRY = 0L
    }
}

/** The graph of one measurement, with its goal (BDY-02). */
@Serializable
data class MeasurementGraphKey(
    val measurementId: Long,
) : NavKey
