package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/*
 * Keys of the body tracker's screens below BodyTrackerKey, the one screen with the tabs Track, History and Graph that the
 * navigation drawer opens (UI-10). The history and the graph are tabs of it, not destinations of their own.
 */

/** All measurements, to enable, disable, reorder, add and reset them. */
@Serializable
data object ManageMeasurementsKey : NavKey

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
