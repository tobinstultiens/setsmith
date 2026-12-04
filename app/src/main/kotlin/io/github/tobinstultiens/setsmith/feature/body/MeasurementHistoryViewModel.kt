package io.github.tobinstultiens.setsmith.feature.body

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEntries
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementChanges
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementGoalRules
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoalKind
import io.github.tobinstultiens.setsmith.core.domain.repository.MeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * One measurement's history, newest first, each entry with its change from the one before ([EntryRow.change]). [name] is empty while loading or if the measurement is gone. [goal] is the
 * measurement's goal and [status] where its latest entry (the first of [entries]) stands against it (BDY-02).
 */
data class MeasurementHistoryUiState(
    val isLoading: Boolean = true,
    val name: String = "",
    val unit: ShownUnit? = null,
    val entries: List<EntryRow> = emptyList(),
    val goal: GoalSummary = GoalSummary(),
    val status: GoalStatus = GoalStatus(),
)

/** The callbacks of a measurement's screen, grouped so the screen's signature stays readable (with the state, the screen's contract). */
data class MeasurementHistoryActions(
    val onBack: () -> Unit = {},
    val onAddEntry: () -> Unit = {},
    val onEntryClick: (Long) -> Unit = {},
    val onReset: () -> Unit = {},
    val onGraph: () -> Unit = {},
    val onSetGoal: (kind: MeasurementGoalKind, value: Double) -> Unit = { _, _ -> },
)

@HiltViewModel(assistedFactory = MeasurementHistoryViewModel.Factory::class)
class MeasurementHistoryViewModel
    @AssistedInject
    constructor(
        @Assisted private val measurementId: Long,
        private val repository: MeasurementRepository,
        private val settings: SettingsRepository,
    ) : ViewModel() {
        val uiState: StateFlow<MeasurementHistoryUiState> =
            combine(
                repository.observeMeasurements().map { all -> all.firstOrNull { it.id == measurementId } },
                repository.observeEntries(measurementId),
                settings.unitSystem,
            ) { measurement, entries, system ->
                if (measurement == null) {
                    MeasurementHistoryUiState(isLoading = false)
                } else {
                    val changes = MeasurementChanges.perEntry(entries, measurement.goal, measurement.unit, system)
                    MeasurementHistoryUiState(
                        isLoading = false,
                        name = measurement.name,
                        unit = measurement.shownUnit(system),
                        entries = entries.map { it.toRow(measurement, system, changes[it.id]) },
                        goal = measurement.goalSummary(system),
                        status = measurement.goalStatus(GoalEntries.of(entries), system),
                    )
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MeasurementHistoryUiState())

        /** Deletes every entry of the measurement. The screen asks for confirmation first. */
        fun reset() {
            viewModelScope.launch { repository.resetMeasurement(measurementId) }
        }

        /**
         * Stores the goal chosen in the goal dialog (BDY-02): [kind] and, for a specific value, [shownValue] in the shown
         * unit. The domain rule converts and checks it ([MeasurementGoalRules.goalFrom]): a value it refuses stores
         * nothing. A specific value is always written, also unchanged, so it starts again from the latest entry (the
         * repository records that start value); an unchanged direction or "no goal" is not written again.
         */
        fun setGoal(
            kind: MeasurementGoalKind,
            shownValue: Double,
        ) {
            viewModelScope.launch {
                val measurement = repository.observeMeasurements().first().firstOrNull { it.id == measurementId }
                val system = settings.unitSystem.first()
                val goal =
                    measurement?.let {
                        MeasurementGoalRules.goalFrom(kind, shownValue, it.unit, system, it.goal)
                    }
                val changed = goal is MeasurementGoal.SpecificValue || goal != measurement?.goal
                if (measurement != null && goal != null && changed) {
                    repository.setGoal(measurementId, goal)
                }
            }
        }

        @AssistedFactory
        interface Factory {
            fun create(measurementId: Long): MeasurementHistoryViewModel
        }
    }
