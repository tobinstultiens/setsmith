package io.github.tobinstultiens.setsmith.feature.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateEnvironment
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateManager
import io.github.tobinstultiens.setsmith.core.domain.update.UpdatePreferences
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

/**
 * What the Home notice and the Settings section show of the in-app update (UPD-01).
 *
 * @property showNotice whether Home shows "Version X is ready": a verified update the user has not put off.
 */
data class UpdateUiState(
    val installedVersion: String = "",
    val autoCheck: Boolean = true,
    val lastCheck: Instant? = null,
    val status: UpdateStatus = UpdateStatus.Idle,
    val showNotice: Boolean = false,
) {
    /**
     * Whether "Check now" can be tapped: the updater is on and no check, download or verification runs. It stays
     * usable while installing, where it first looks whether the install stalled (it may have sent no result).
     */
    val canCheck: Boolean
        get() =
            status != UpdateStatus.Unavailable &&
                status !is UpdateStatus.Checking &&
                status !is UpdateStatus.Downloading &&
                status !is UpdateStatus.Verifying
}

/**
 * The state of the one [UpdateManager] of the process, for the Home notice and the Settings section. Each has its
 * own instance; both show the same state, which lives in the manager and so survives rotation and navigation.
 */
@HiltViewModel
class UpdateViewModel
    @Inject
    constructor(
        private val manager: UpdateManager,
        private val preferences: UpdatePreferences,
        environment: UpdateEnvironment,
    ) : ViewModel() {
        private val initial =
            UpdateUiState(installedVersion = environment.installedVersionName, status = manager.state.value.status)

        val uiState: StateFlow<UpdateUiState> =
            combine(manager.state, preferences.autoCheck, preferences.lastCheck) { state, autoCheck, lastCheck ->
                initial.copy(
                    autoCheck = autoCheck,
                    lastCheck = lastCheck,
                    status = state.status,
                    showNotice = state.showNotice,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

        fun onCheckNow() = manager.checkNow()

        fun onDownload() = manager.download()

        fun onInstall() = manager.install()

        fun onLater() = manager.later()

        fun onAutoCheckChange(enabled: Boolean) {
            viewModelScope.launch { preferences.setAutoCheck(enabled) }
        }
    }
