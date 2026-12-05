package io.github.tobinstultiens.setsmith.feature.body

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryContext
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryContextRules
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementConversion
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementRules
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementShown
import io.github.tobinstultiens.setsmith.core.domain.model.Measurement
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.repository.MeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDateTime
import io.github.tobinstultiens.setsmith.navigation.MeasurementEntryKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The entry being added or changed. [value] is in the shown unit. [isFinished] turns true once the
 * entry is saved or deleted; the screen then closes. [context] is the line above the value field: the measurement's
 * last entry before this one, how long ago it was recorded and the difference from the typed value; null without an
 * earlier entry.
 */
data class EntryEditorUiState(
    val isLoading: Boolean = true,
    val isNew: Boolean = true,
    val measurementName: String = "",
    val unit: ShownUnit? = null,
    val value: Double = 0.0,
    val dateTime: LocalDateTime? = null,
    val comment: String = "",
    val canSave: Boolean = false,
    val isFinished: Boolean = false,
    val context: EntryContext? = null,
)

/**
 * Adds or changes one entry. The draft (value, date and time, comment) is kept in the
 * [SavedStateHandle], so it survives rotation and the app being killed in the background.
 * A new entry starts at the current time and the measurement's latest value.
 */
@HiltViewModel(assistedFactory = EntryEditorViewModel.Factory::class)
class EntryEditorViewModel
    @AssistedInject
    constructor(
        @Assisted private val key: MeasurementEntryKey,
        private val repository: MeasurementRepository,
        private val settings: SettingsRepository,
        private val savedState: SavedStateHandle,
        private val currentDateTime: CurrentDateTime,
    ) : ViewModel() {
        private val isNew = key.entryId == MeasurementEntryKey.NEW_ENTRY
        private val measurement: Flow<Measurement?> =
            repository.observeMeasurements().map { all -> all.firstOrNull { it.id == key.measurementId } }
        private var writing: Job? = null

        private data class Draft(
            val value: Double?,
            val dateTime: String?,
            val comment: String,
            val isFinished: Boolean,
        )

        private val draft: Flow<Draft> =
            combine(
                savedState.getStateFlow<Double?>(KEY_VALUE, null),
                savedState.getStateFlow<String?>(KEY_DATE_TIME, null),
                savedState.getStateFlow(KEY_COMMENT, ""),
                savedState.getStateFlow(KEY_FINISHED, false),
                ::Draft,
            )

        val uiState: StateFlow<EntryEditorUiState> =
            combine(
                measurement,
                settings.unitSystem,
                draft,
                repository.observeEntries(key.measurementId),
            ) { measurement, system, draft, entries ->
                val value = draft.value ?: 0.0
                val dateTime = draft.dateTime?.let(LocalDateTime::parse)
                EntryEditorUiState(
                    isLoading = measurement == null || draft.dateTime == null,
                    isNew = isNew,
                    measurementName = measurement?.name.orEmpty(),
                    unit = measurement?.shownUnit(system),
                    value = value,
                    dateTime = dateTime,
                    comment = draft.comment,
                    canSave =
                        measurement != null && draft.dateTime != null &&
                            MeasurementRules.isValidEntryValue(
                                value,
                            ),
                    isFinished = draft.isFinished,
                    context =
                        if (measurement == null || dateTime == null) {
                            null
                        } else {
                            EntryContextRules.of(
                                entries = entries,
                                dateTime = dateTime,
                                editedId = key.entryId,
                                typedShown = value,
                                today = currentDateTime().toLocalDate(),
                                measurement = MeasurementShown(measurement.goal, measurement.unit, system),
                            )
                        },
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EntryEditorUiState(isNew = isNew))

        init {
            // Not `contains`: getStateFlow above registers the key with its null default.
            if (savedState.get<String>(KEY_DATE_TIME) == null) viewModelScope.launch { startDraft() }
        }

        private suspend fun startDraft() {
            val measurement = measurement.first() ?: return
            val system = settings.unitSystem.first()
            val existing = if (isNew) null else repository.getEntry(key.entryId)
            if (!isNew && existing == null) {
                // The entry was deleted meanwhile (a stale back stack): there is nothing to edit.
                savedState[KEY_FINISHED] = true
                return
            }
            val startValue =
                existing?.value ?: repository
                    .observeEntries(measurement.id)
                    .first()
                    .firstOrNull()
                    ?.value
            savedState[KEY_VALUE] =
                startValue?.let { MeasurementConversion.toShown(it, measurement.unit, system) } ?: 0.0
            savedState[KEY_COMMENT] = existing?.comment.orEmpty()
            // Written last: its presence marks the draft as started.
            savedState[KEY_DATE_TIME] = (existing?.dateTime ?: currentDateTime()).toString()
        }

        /** Empties the draft of a new entry: no value, no comment, the date and time of now. */
        fun clear() {
            savedState[KEY_VALUE] = 0.0
            savedState[KEY_COMMENT] = ""
            savedState[KEY_DATE_TIME] = currentDateTime().toString()
        }

        fun onValueChange(value: Double) {
            savedState[KEY_VALUE] = value
        }

        fun onDateChange(date: LocalDate) {
            updateDateTime { it.with(date) }
        }

        fun onTimeChange(time: LocalTime) {
            updateDateTime { it.with(time) }
        }

        fun onCommentChange(comment: String) {
            savedState[KEY_COMMENT] = comment
        }

        private fun updateDateTime(change: (LocalDateTime) -> LocalDateTime) {
            val current = savedState.get<String>(KEY_DATE_TIME) ?: return
            savedState[KEY_DATE_TIME] = change(LocalDateTime.parse(current)).toString()
        }

        /**
         * Stores the entry and finishes. Ignored while the value is not valid or a write is running. An
         * unchanged value keeps its stored number exactly (see [MeasurementConversion.storedAfterEdit]);
         * an entry deleted meanwhile is not written back.
         */
        fun save() {
            write {
                val measurement = measurement.first() ?: return@write
                val value = savedState.get<Double>(KEY_VALUE) ?: return@write
                val dateTime = savedState.get<String>(KEY_DATE_TIME)?.let(LocalDateTime::parse) ?: return@write
                if (!MeasurementRules.isValidEntryValue(value)) return@write
                val original = if (isNew) null else repository.getEntry(key.entryId)
                if (!isNew && original == null) {
                    savedState[KEY_FINISHED] = true
                    return@write
                }
                val system = settings.unitSystem.first()
                repository.saveEntry(
                    MeasurementEntry(
                        id = key.entryId,
                        measurementId = measurement.id,
                        dateTime = dateTime,
                        value = MeasurementConversion.storedAfterEdit(original?.value, value, measurement.unit, system),
                        comment = savedState.get<String>(KEY_COMMENT).orEmpty().trim(),
                    ),
                )
                savedState[KEY_FINISHED] = true
            }
        }

        /** Deletes the entry being changed and finishes. The screen asks for confirmation first. */
        fun delete() {
            if (isNew) return
            write {
                repository.deleteEntry(key.entryId)
                savedState[KEY_FINISHED] = true
            }
        }

        /** Runs one write at a time and none after finishing, so a double tap cannot store an entry twice. */
        private fun write(block: suspend () -> Unit) {
            if (writing?.isActive == true || savedState.get<Boolean>(KEY_FINISHED) == true) return
            writing = viewModelScope.launch { block() }
        }

        @AssistedFactory
        interface Factory {
            fun create(key: MeasurementEntryKey): EntryEditorViewModel
        }

        private companion object {
            const val KEY_VALUE = "value"
            const val KEY_DATE_TIME = "dateTime"
            const val KEY_COMMENT = "comment"
            const val KEY_FINISHED = "finished"
        }
    }
