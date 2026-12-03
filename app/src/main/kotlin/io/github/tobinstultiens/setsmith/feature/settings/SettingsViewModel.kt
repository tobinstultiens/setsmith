package io.github.tobinstultiens.setsmith.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.OneRepMax
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.core.domain.usecase.RebuildPersonalRecordsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Where "Recalculate personal records" is: not started, running, or done with [Done.changedMarks] marks changed. */
sealed interface Recalculation {
    data object Idle : Recalculation

    data object Running : Recalculation

    data class Done(
        val changedMarks: Int,
    ) : Recalculation
}

/**
 * What the settings screen shows (SET-01 adds the other settings): the first day of the week and the personal
 * record settings of PRG-02.
 */
data class SettingsUiState(
    val weekStart: WeekStart = WeekStart.Default,
    val markSetsComplete: Boolean = false,
    val autoSelectNextSet: Boolean = false,
    val trackRecords: Boolean = true,
    val repCap: Int = OneRepMax.DEFAULT_REP_CAP,
    val recalculation: Recalculation = Recalculation.Idle,
)

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val settings: SettingsRepository,
        private val rebuildRecords: RebuildPersonalRecordsUseCase,
    ) : ViewModel() {
        private val recalculation = MutableStateFlow<Recalculation>(Recalculation.Idle)

        val uiState: StateFlow<SettingsUiState> =
            combine(
                combine(settings.weekStart, settings.markSetsComplete, settings.autoSelectNextSet, ::Triple),
                combine(settings.trackPersonalRecords, settings.recordRepCap, recalculation, ::Triple),
            ) { (weekStart, markComplete, autoSelect), (trackRecords, repCap, recalculated) ->
                SettingsUiState(weekStart, markComplete, autoSelect, trackRecords, repCap, recalculated)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

        fun onWeekStartChange(weekStart: WeekStart) {
            viewModelScope.launch { settings.setWeekStart(weekStart) }
        }

        fun onMarkSetsCompleteChange(enabled: Boolean) {
            viewModelScope.launch { settings.setMarkSetsComplete(enabled) }
        }

        fun onAutoSelectNextSetChange(enabled: Boolean) {
            viewModelScope.launch { settings.setAutoSelectNextSet(enabled) }
        }

        /** "Track personal records" was switched; the stored marks are kept up to date either way. */
        fun onTrackRecordsChange(track: Boolean) {
            viewModelScope.launch { settings.setTrackPersonalRecords(track) }
        }

        /** The rep cap of the estimated 1RM changed to [cap]; values outside 1 to 15 are ignored. */
        fun onRepCapChange(cap: Int) {
            if (cap !in 1..OneRepMax.MAX_RECORD_REPS) return
            viewModelScope.launch { settings.setRecordRepCap(cap) }
        }

        /**
         * Rebuilds the record marks of every exercise; the state says when it is done. A second tap while it runs
         * does nothing.
         */
        fun onRecalculateClick() {
            if (recalculation.value == Recalculation.Running) return
            recalculation.value = Recalculation.Running
            viewModelScope.launch {
                val changed =
                    try {
                        rebuildRecords.forAllExercises()
                    } finally {
                        if (recalculation.value == Recalculation.Running) recalculation.value = Recalculation.Idle
                    }
                recalculation.value = Recalculation.Done(changed)
            }
        }
    }
