package io.github.tobinstultiens.setsmith

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** What the activity needs before it can draw: the stored theme choice. */
sealed interface MainUiState {
    /** The stored settings are not read yet; draw nothing so the wrong theme never flashes. */
    data object Loading : MainUiState

    data class Ready(
        val themeMode: ThemeMode,
    ) : MainUiState
}

@HiltViewModel
class MainViewModel
    @Inject
    constructor(
        settings: SettingsRepository,
    ) : ViewModel() {
        val uiState: StateFlow<MainUiState> =
            settings.themeMode
                .map<ThemeMode, MainUiState> { MainUiState.Ready(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState.Loading)
    }
