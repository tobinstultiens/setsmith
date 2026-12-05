package io.github.tobinstultiens.setsmith

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.repository.BackupRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.core.domain.usecase.RebuildPersonalRecordsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the activity needs before it can draw: the stored theme choice, the effective first day of the week (for the date pickers), and whether to report a failed restore. */
sealed interface MainUiState {
    /** The stored settings are not read yet; draw nothing so the wrong theme never flashes. */
    data object Loading : MainUiState

    /**
     * @property restoreFailed the restore committed before this start could not be put in place and the data from
     *   before it was kept (DAT-01); shown once, at start, until [MainViewModel.onRestoreFailureShown].
     */
    data class Ready(
        val themeMode: ThemeMode,
        val restoreFailed: Boolean = false,
        val weekStart: WeekStart = WeekStart.Default,
    ) : MainUiState
}

@HiltViewModel
class MainViewModel
    @Inject
    constructor(
        settings: SettingsRepository,
        backups: BackupRepository,
        rebuildRecords: RebuildPersonalRecordsUseCase,
    ) : ViewModel() {
        private val restoreFailed = MutableStateFlow(false)

        val uiState: StateFlow<MainUiState> =
            combine<ThemeMode, Boolean, WeekStart, MainUiState>(
                settings.themeMode,
                restoreFailed,
                settings.weekStart,
            ) { theme, failed, weekStart ->
                MainUiState.Ready(theme, failed, weekStart)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState.Loading)

        init {
            viewModelScope.launch {
                if (backups.takeFailedRestore()) restoreFailed.value = true
            }
            // Marks of sets logged before personal records existed: rebuilt once, off the main thread, while
            // trophies are simply absent. Does nothing when the database says its marks are current.
            viewModelScope.launch { rebuildRecords.ifStale() }
        }

        fun onRestoreFailureShown() {
            restoreFailed.value = false
        }
    }
