package io.github.tobinstultiens.setsmith.feature.data

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupFileName
import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import io.github.tobinstultiens.setsmith.core.domain.repository.BackupRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject

/**
 * Backup and restore (DAT-01). Back up: ask for a destination with a timestamped name, then write. Restore:
 * check the picked file completely, ask for confirmation, commit, and ask for a restart. Only one action
 * runs at a time; actions arriving while one runs are ignored.
 */
@HiltViewModel
class BackupViewModel
    @Inject
    constructor(
        private val backups: BackupRepository,
        private val clock: Clock,
    ) : ViewModel() {
        private val state = MutableStateFlow(BackupUiState())

        val uiState: StateFlow<BackupUiState> =
            state.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), state.value)

        init {
            viewModelScope.launch {
                if (backups.takeFailedRestore()) {
                    state.update { it.copy(message = BackupMessage.PreviousRestoreFailed) }
                }
            }
        }

        /** Asks for the place to save a new backup. */
        fun onBackUpClick() {
            startIfIdle { it.copy(saveRequest = fileName()) }
        }

        fun onSaveRequestShown() {
            state.update { it.copy(saveRequest = null) }
        }

        /** Writes the backup to [uri], the document the user created; null if the picker was cancelled. */
        fun onBackupDestinationChosen(uri: String?) {
            if (uri == null || state.value.work != null) return
            state.update { it.copy(work = BackupWork.BACKING_UP, message = null) }
            viewModelScope.launch {
                val saved = backups.writeBackup(uri)
                state.update {
                    it.copy(
                        work = null,
                        message = if (saved) BackupMessage.BackupSaved else BackupMessage.BackupFailed,
                    )
                }
            }
        }

        /** Writes a backup for the share sheet. */
        fun onShareClick() {
            if (!startIfIdle { it.copy(work = BackupWork.BACKING_UP) }) return
            viewModelScope.launch {
                val uri = backups.writeShareableBackup(fileName())
                state.update {
                    it.copy(
                        work = null,
                        shareRequest = uri,
                        message =
                            if (uri ==
                                null
                            ) {
                                BackupMessage.BackupFailed
                            } else {
                                null
                            },
                    )
                }
            }
        }

        fun onShareRequestShown() {
            state.update { it.copy(shareRequest = null) }
        }

        /** Checks the file the user picked; null if the picker was cancelled. Nothing is replaced yet. */
        fun onRestoreFileChosen(uri: String?) {
            if (uri == null || !startIfIdle { it.copy(work = BackupWork.CHECKING) }) return
            viewModelScope.launch {
                when (val preparation = backups.prepareRestore(uri)) {
                    is RestorePreparation.Ready -> {
                        state.update { it.copy(work = null, restoreCandidate = preparation.summary) }
                    }

                    is RestorePreparation.Refused -> {
                        state.update {
                            it.copy(
                                work = null,
                                message = BackupMessage.RestoreRefused(preparation.reason),
                            )
                        }
                    }
                }
            }
        }

        /** The user confirmed that all current data is replaced. */
        fun onRestoreConfirmed() {
            if (state.value.restoreCandidate == null || state.value.work != null) return
            state.update { it.copy(restoreCandidate = null, work = BackupWork.RESTORING) }
            viewModelScope.launch {
                if (backups.commitRestore()) {
                    // Stays busy: the route restarts the app, which puts the backup in place.
                    state.update { it.copy(restartRequired = true) }
                } else {
                    state.update { it.copy(work = null, message = BackupMessage.RestoreFailed) }
                }
            }
        }

        fun onRestoreDismissed() {
            if (state.value.restoreCandidate == null) return
            state.update { it.copy(restoreCandidate = null) }
            viewModelScope.launch { backups.discardPreparedRestore() }
        }

        /** Applies [start] and returns true if nothing else is running; clears the last message. */
        private fun startIfIdle(start: (BackupUiState) -> BackupUiState): Boolean {
            var started = false
            state.update { current ->
                // update may run this more than once; only the attempt that is stored counts.
                started = false
                if (current.isBusy || current.saveRequest != null || current.shareRequest != null) {
                    current
                } else {
                    started = true
                    start(current.copy(message = null))
                }
            }
            return started
        }

        private fun fileName(): String = BackupFileName.at(LocalDateTime.now(clock))
    }
