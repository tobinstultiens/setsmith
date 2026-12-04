package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEntries
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementGoalRules
import io.github.tobinstultiens.setsmith.core.domain.model.BuiltInMeasurement
import io.github.tobinstultiens.setsmith.core.domain.model.Measurement
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.model.TrackedMeasurement
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** In-memory [MeasurementRepository] for tests. Keeps the ordering contracts of the real one. */
class FakeMeasurementRepository(
    initialMeasurements: List<Measurement> = builtInMeasurements(),
    initialEntries: List<MeasurementEntry> = emptyList(),
) : MeasurementRepository {
    private val measurements = MutableStateFlow(initialMeasurements)
    private val entries = MutableStateFlow(initialEntries)
    private var nextMeasurementId = (initialMeasurements.maxOfOrNull { it.id } ?: 0) + 1
    private var nextEntryId = (initialEntries.maxOfOrNull { it.id } ?: 0) + 1

    private val newestFirst = compareByDescending<MeasurementEntry> { it.dateTime }.thenByDescending { it.id }

    override fun observeMeasurements(): Flow<List<Measurement>> =
        measurements.map { all -> all.sortedWith(compareBy({ it.position }, { it.id })) }

    override fun observeTrackedMeasurements(): Flow<List<TrackedMeasurement>> =
        combine(observeMeasurements(), entries) { all, allEntries ->
            all.filter { it.isEnabled }.map { measurement ->
                val goalEntries = GoalEntries.of(allEntries.filter { it.measurementId == measurement.id })
                TrackedMeasurement(measurement, goalEntries.latest, goalEntries.previous, goalEntries.first)
            }
        }

    override suspend fun addMeasurement(
        name: String,
        unit: MeasurementUnit,
        customUnit: String,
    ): Measurement {
        lateinit var stored: Measurement
        measurements.update { all ->
            stored =
                Measurement(
                    id = nextMeasurementId++,
                    name = name,
                    unit = unit,
                    customUnit = if (unit == MeasurementUnit.CUSTOM) customUnit else "",
                    position = (all.maxOfOrNull { it.position } ?: -1) + 1,
                )
            all + stored
        }
        return stored
    }

    override suspend fun setMeasurementEnabled(
        id: Long,
        enabled: Boolean,
    ) {
        measurements.update { all -> all.map { if (it.id == id) it.copy(isEnabled = enabled) else it } }
    }

    override suspend fun reorderMeasurements(ids: List<Long>) {
        measurements.update { all ->
            all.map { measurement ->
                val index = ids.indexOf(measurement.id)
                if (index >= 0) measurement.copy(position = index) else measurement
            }
        }
    }

    override suspend fun resetMeasurement(id: Long) {
        entries.update { all -> all.filterNot { it.measurementId == id } }
    }

    /** Writes refused by [setGoal] are not counted. */
    var goalWrites = 0
        private set

    override suspend fun setGoal(
        id: Long,
        goal: MeasurementGoal,
    ): Boolean {
        if (measurements.value.none { it.id == id } || !MeasurementGoalRules.isValid(goal)) return false
        // The start value is recorded here, as the real repository does: the latest entry at the moment of saving.
        val stored =
            when (goal) {
                is MeasurementGoal.SpecificValue -> {
                    val latest = entries.value.filter { it.measurementId == id }.minWithOrNull(newestFirst)
                    goal.copy(start = latest?.value)
                }

                else -> {
                    goal
                }
            }
        measurements.update { all -> all.map { if (it.id == id) it.copy(goal = stored) else it } }
        goalWrites++
        return true
    }

    override fun observeEntries(measurementId: Long): Flow<List<MeasurementEntry>> =
        entries.map { all -> all.filter { it.measurementId == measurementId }.sortedWith(newestFirst) }

    /** Every entry of every measurement, in no particular order; for [FakeMeasurementHistoryRepository]. */
    fun observeAllEntries(): Flow<List<MeasurementEntry>> = entries

    override suspend fun getEntry(id: Long): MeasurementEntry? = entries.value.firstOrNull { it.id == id }

    override suspend fun saveEntry(entry: MeasurementEntry): Long {
        require(measurements.value.any { it.id == entry.measurementId }) { "No measurement ${entry.measurementId}" }
        if (entry.id == 0L) {
            val stored = entry.copy(id = nextEntryId++)
            entries.update { it + stored }
            return stored.id
        }
        entries.update { all -> all.map { if (it.id == entry.id) entry else it } }
        return entry.id
    }

    override suspend fun deleteEntry(id: Long) {
        entries.update { all -> all.filterNot { it.id == id } }
    }

    companion object {
        /** The built-in measurements as a new installation has them, with ids 1 to 11 in their order. */
        fun builtInMeasurements(): List<Measurement> =
            BuiltInMeasurement.entries.mapIndexed { index, builtIn ->
                Measurement(
                    id = index + 1L,
                    name = builtInNames.getValue(builtIn),
                    unit =
                        when (builtIn) {
                            BuiltInMeasurement.BODY_WEIGHT -> MeasurementUnit.SYSTEM_WEIGHT
                            BuiltInMeasurement.BODY_FAT -> MeasurementUnit.PERCENT
                            else -> MeasurementUnit.SYSTEM_LENGTH
                        },
                    builtIn = builtIn,
                    isEnabled = builtIn == BuiltInMeasurement.BODY_WEIGHT || builtIn == BuiltInMeasurement.BODY_FAT,
                    position = index,
                )
            }

        private val builtInNames =
            mapOf(
                BuiltInMeasurement.BODY_WEIGHT to "Body Weight",
                BuiltInMeasurement.BODY_FAT to "Body Fat",
                BuiltInMeasurement.NECK to "Neck",
                BuiltInMeasurement.SHOULDERS to "Shoulders",
                BuiltInMeasurement.CHEST to "Chest",
                BuiltInMeasurement.UPPER_ARM to "Upper Arm",
                BuiltInMeasurement.FOREARM to "Forearm",
                BuiltInMeasurement.WAIST to "Waist",
                BuiltInMeasurement.HIPS to "Hips",
                BuiltInMeasurement.THIGH to "Thigh",
                BuiltInMeasurement.CALF to "Calf",
            )
    }
}
