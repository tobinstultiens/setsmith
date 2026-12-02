package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel
    @Inject
    constructor(
        currentDate: CurrentDate,
        private val settings: SettingsRepository,
    ) : ViewModel() {
        private val today = currentDate()

        val uiState: StateFlow<HomeUiState> =
            settings.themeMode
                .map { HomeUiState(date = today, themeMode = it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState(date = today))

        /**
         * Switches to the next theme choice: follow system, light, dark, and around again.
         * A stand-in until the settings screen (SET-01) offers the choice.
         */
        fun onThemeClick() {
            val modes = ThemeMode.entries
            val next = modes[(modes.indexOf(uiState.value.themeMode) + 1) % modes.size]
            viewModelScope.launch { settings.setThemeMode(next) }
        }
    }
