package io.github.tobinstultiens.setsmith.feature.data.export

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.export.ExportKind
import io.github.tobinstultiens.setsmith.core.domain.export.ExportResult
import io.github.tobinstultiens.setsmith.core.domain.repository.CsvExportRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * CSV export (DAT-03). The user picks an optional date range, then saves or shares one of the two files. Saving
 * asks the route to open the file picker with a suggested name and writes when a destination is chosen; sharing
 * writes a file for the share sheet. Only one export runs at a time; actions arriving meanwhile are ignored.
 *
 * The range is kept in the saved state, so it survives the app being killed in the background.
 */
@HiltViewModel
class ExportViewModel
    @Inject
    constructor(
        private val savedStateHandle: SavedStateHandle,
        private val exports: CsvExportRepository,
        private val currentDate: CurrentDate,
    ) : ViewModel() {
        private val state =
            MutableStateFlow(
                ExportUiState(
                    start = savedStateHandle.get<String>(KEY_START)?.let(LocalDate::parse),
                    end = savedStateHandle.get<String>(KEY_END)?.let(LocalDate::parse),
                ),
            )

        val uiState: StateFlow<ExportUiState> =
            state.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), state.value)

        /** The file the open picker is for; set when the route has shown the request. */
        private var pickerKind: ExportKind? = null

        /** Sets the first day of the range; null means from the beginning. */
        fun onStartChanged(date: LocalDate?) {
            savedStateHandle[KEY_START] = date?.toString()
            state.update { it.copy(start = date, message = null) }
        }

        /** Sets the last day of the range; null means up to the latest. */
        fun onEndChanged(date: LocalDate?) {
            savedStateHandle[KEY_END] = date?.toString()
            state.update { it.copy(end = date, message = null) }
        }

        /** Asks for the place to save the [kind] file. */
        fun onSaveClick(kind: ExportKind) {
            state.update { current ->
                if (current.isBusy || !current.isRangeValid) {
                    current
                } else {
                    current.copy(saveRequest = SaveRequest(kind, kind.fileName(currentDate())), message = null)
                }
            }
        }

        fun onSaveRequestShown() {
            pickerKind = state.value.saveRequest?.kind
            state.update { it.copy(saveRequest = null) }
        }

        /** Writes the file to [uri], the document the user created; null if the picker was cancelled. */
        fun onDestinationChosen(uri: String?) {
            val kind = pickerKind
            pickerKind = null
            if (uri == null || kind == null || state.value.work != null) return
            val range = state.value.range
            state.update { it.copy(work = kind, message = null) }
            viewModelScope.launch {
                finish(kind, exports.exportTo(kind, range, uri), share = false)
            }
        }

        /** Writes the [kind] file for the share sheet. */
        fun onShareClick(kind: ExportKind) {
            var started = false
            state.update { current ->
                started = !current.isBusy && current.isRangeValid
                if (started) current.copy(work = kind, message = null) else current
            }
            if (!started) return
            val range = state.value.range
            viewModelScope.launch {
                finish(kind, exports.exportForSharing(kind, range, kind.fileName(currentDate())), share = true)
            }
        }

        fun onShareRequestShown() {
            state.update { it.copy(shareRequest = null) }
        }

        private fun finish(
            kind: ExportKind,
            result: ExportResult,
            share: Boolean,
        ) {
            state.update {
                when (result) {
                    is ExportResult.Done -> {
                        it.copy(
                            work = null,
                            shareRequest = if (share) result.uri else null,
                            message = ExportMessage.Exported(kind, result.rows),
                        )
                    }

                    ExportResult.Failed -> {
                        it.copy(work = null, message = ExportMessage.Failed)
                    }
                }
            }
        }

        private companion object {
            const val KEY_START = "export_start"
            const val KEY_END = "export_end"
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
