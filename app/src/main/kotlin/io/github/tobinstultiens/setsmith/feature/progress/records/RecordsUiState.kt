package io.github.tobinstultiens.setsmith.feature.progress.records

import io.github.tobinstultiens.setsmith.core.domain.calc.ActualRecord
import io.github.tobinstultiens.setsmith.core.domain.calc.EstimatedRecords
import io.github.tobinstultiens.setsmith.core.domain.calc.OneRepMax
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.time.LocalDate

/**
 * What the records screen shows for one weight-and-reps exercise.
 *
 * @property unitSystem the unit system whose weight unit the exercise's weights are shown in (its own weight unit
 *   resolved against the app's).
 * @property start the first date counted, or null for no limit; [end] the last, both included.
 * @property repCap the most reps a set may have to count towards the best estimated 1RM (the setting).
 * @property actual the actual records in the date range, lowest rep count first.
 * @property estimated the estimated records in the date range, or null when no set counts.
 */
data class RecordsUiState(
    val isLoading: Boolean = true,
    val exerciseName: String = "",
    val unitSystem: UnitSystem = UnitSystem.Default,
    val start: LocalDate? = null,
    val end: LocalDate? = null,
    val repCap: Int = OneRepMax.DEFAULT_REP_CAP,
    val actual: List<ActualRecord> = emptyList(),
    val estimated: EstimatedRecords? = null,
)
