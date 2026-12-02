package io.github.tobinstultiens.setsmith.feature.data

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupRules
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupSchedule
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupStatus
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupFileName
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderProblem
import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import io.github.tobinstultiens.setsmith.core.domain.repository.AutomaticBackupStateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.BackupFolderRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.BackupRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.ChooseBackupFolderUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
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
 *
 * A restore that could not be installed is reported when the app starts (`MainViewModel`), not here.
 *
 * Automatic backup (DAT-02): choose or turn off the folder, show the last backup and any problem with the folder,
 * and "Back up now", which runs the same background work as the scheduled backup. The folder is checked again
 * whenever the screen opens and after every backup, so a lost permission shows without waiting for a workout.
 */
@HiltViewModel
class BackupViewModel
    @Inject
    constructor(
        private val backups: BackupRepository,
        private val clock: Clock,
        private val automaticBackups: AutomaticBackupStateRepository,
        private val folders: BackupFolderRepository,
        private val scheduler: AutomaticBackupScheduler,
        private val chooseFolder: ChooseBackupFolderUseCase,
    ) : ViewModel() {
        private val state = MutableStateFlow(BackupUiState())

        /** Counts the folders chosen on this screen: choosing the same folder again changes no status, but is checked. */
        private val choices = MutableStateFlow(0)

        /**
         * A problem found just now with the folder whose URI is paired with it; checked again whenever the folder or
         * the last run changes, and after every choice of a folder. Only counts for that folder, so a new choice never
         * shows the old folder's problem.
         */
        private val currentProblem: Flow<Pair<String, FolderProblem?>?> =
            combine(
                automaticBackups.status.map { it.folder to it.lastAttempt }.distinctUntilChanged(),
                choices,
            ) { (folder, _), _ -> folder }
                .map { folder -> folder?.let { it.uri to folders.check(it.uri) } }
                .onStart { emit(null) }

        val uiState: StateFlow<BackupUiState> =
            combine(
                state,
                automaticBackups.status,
                scheduler.schedule.onStart { emit(AutomaticBackupSchedule()) },
                currentProblem,
            ) { screen, status, schedule, checked ->
                val problem = checked?.takeIf { it.first == status.folder?.uri }?.second
                screen.copy(automatic = automaticState(status, schedule, problem))
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), state.value)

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

        /**
         * Keeps the folder the user picked for automatic backups; null if the picker was cancelled. Choosing the same
         * folder again, as the app asks after a lost permission, keeps the record of its backups.
         */
        fun onFolderChosen(uri: String?) {
            if (uri == null) return
            state.update { it.copy(message = null) }
            viewModelScope.launch {
                if (chooseFolder(uri) == null) state.update { it.copy(message = BackupMessage.FolderNotKept) }
                choices.update { it + 1 }
            }
        }

        /** Runs an automatic backup now, in the background like a scheduled one. */
        fun onBackUpNowClick() {
            if (!uiState.value.automatic.canBackUpNow) return
            scheduler.runNow()
        }

        /** Turns automatic backup off; the backups already in the folder stay. */
        fun onTurnOffAutomaticClick() {
            viewModelScope.launch {
                val folder = automaticBackups.status.first().folder ?: return@launch
                scheduler.cancel()
                automaticBackups.setFolder(null)
                folders.release(folder.uri)
            }
        }

        private fun automaticState(
            status: AutomaticBackupStatus,
            schedule: AutomaticBackupSchedule,
            problem: FolderProblem?,
        ) = AutomaticBackupUiState(
            folderName = status.folder?.name,
            health = AutomaticBackupRules.health(status, problem, schedule),
            running = status.folder != null && schedule.running,
            nextRunAt = schedule.nextRunAt.takeIf { status.folder != null },
        )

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
