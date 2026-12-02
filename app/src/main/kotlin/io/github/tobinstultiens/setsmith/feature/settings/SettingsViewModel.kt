package io.github.tobinstultiens.setsmith.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the settings screen shows of the stored preferences (SET-01 adds the other settings). */
data class SettingsUiState(
    val weekStart: WeekStart = WeekStart.Default,
    val markSetsComplete: Boolean = false,
    val autoSelectNextSet: Boolean = false,
)

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val settings: SettingsRepository,
    ) : ViewModel() {
        val uiState: StateFlow<SettingsUiState> =
            combine(settings.weekStart, settings.markSetsComplete, settings.autoSelectNextSet, ::SettingsUiState)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

        fun onWeekStartChange(weekStart: WeekStart) {
            viewModelScope.launch { settings.setWeekStart(weekStart) }
        }

        fun onMarkSetsCompleteChange(enabled: Boolean) {
            viewModelScope.launch { settings.setMarkSetsComplete(enabled) }
        }

        fun onAutoSelectNextSetChange(enabled: Boolean) {
            viewModelScope.launch { settings.setAutoSelectNextSet(enabled) }
        }
    }
