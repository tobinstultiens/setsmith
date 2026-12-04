package io.github.tobinstultiens.setsmith.shared

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.calc.RecordHistory
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.DateTimeException
import java.time.LocalDate

/**
 * What the record history panel shows: [reps] is the rep count whose history is open, or null while the panel is
 * closed. [entries] are the sets that were records at exactly that many reps, newest first (`RecordHistory`), their
 * weights shown in [unitSystem]'s unit; [isLoading] until the exercise's sets are read.
 */
data class RecordHistoryUiState(
    val reps: Int? = null,
    val isLoading: Boolean = false,
    val unitSystem: UnitSystem = UnitSystem.Default,
    val entries: List<WorkoutSet> = emptyList(),
) {
    val isOpen: Boolean get() = reps != null
}

/**
 * Drives the record history panel of one exercise, the same panel wherever it is opened from: a trophy on the training
 * screen's Track list or History tab, and a rep count of the records screen. Which rep count is open (and the dates
 * the records screen limits the history to) is kept in [SavedStateHandle], so an open panel survives rotation and the
 * app being killed. The sets are read when the panel opens, so a changed set shows the next time; the history itself is
 * the domain rule `RecordHistory`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = RecordHistoryViewModel.Factory::class)
class RecordHistoryViewModel
    @AssistedInject
    constructor(
        @Assisted private val exerciseId: Long,
        private val savedState: SavedStateHandle,
        settings: SettingsRepository,
        private val exercises: ExerciseRepository,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(exerciseId: Long): RecordHistoryViewModel
        }

        private val openReps = savedState.getStateFlow<Int?>(KEY_REPS, null)
        private val from = savedState.getStateFlow<String?>(KEY_FROM, null)
        private val to = savedState.getStateFlow<String?>(KEY_TO, null)

        val uiState: StateFlow<RecordHistoryUiState> =
            combine(openReps, from, to, exercises.observeExercises(), settings.unitSystem) {
                reps,
                start,
                end,
                all,
                appSystem,
                ->
                Input(reps, parseDate(start), parseDate(end), all.firstOrNull { it.id == exerciseId }, appSystem)
            }.mapLatest { input -> stateFor(input) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), RecordHistoryUiState())

        private suspend fun stateFor(input: Input): RecordHistoryUiState {
            val reps = input.reps
            val exercise = input.exercise
            return when {
                reps == null -> RecordHistoryUiState()
                exercise == null -> RecordHistoryUiState(reps = reps, isLoading = true)
                else -> openState(reps, exercise, input)
            }
        }

        private suspend fun openState(
            reps: Int,
            exercise: Exercise,
            input: Input,
        ): RecordHistoryUiState {
            val sets = PersonalRecords.inRange(exercises.getLoggedSets(exerciseId), input.from, input.to)
            return RecordHistoryUiState(
                reps = reps,
                unitSystem = WeightUnitRules.resolve(exercise.weightUnit, input.appSystem),
                entries = RecordHistory.of(exercise.type, sets, reps),
            )
        }

        /**
         * Opens the history of [reps] repetitions. With [from] and [to] (both included, either may be null for no
         * limit) only the sets of those dates count, as on the records screen, so the newest entry is the row that was
         * tapped.
         */
        fun onOpen(
            reps: Int,
            from: LocalDate? = null,
            to: LocalDate? = null,
        ) {
            savedState[KEY_FROM] = from?.toString()
            savedState[KEY_TO] = to?.toString()
            savedState[KEY_REPS] = reps
        }

        /** Closes the panel. */
        fun onDismiss() {
            savedState[KEY_REPS] = null
        }

        private data class Input(
            val reps: Int?,
            val from: LocalDate?,
            val to: LocalDate?,
            val exercise: Exercise?,
            val appSystem: UnitSystem,
        )

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
            const val KEY_REPS = "recordHistoryReps"
            const val KEY_FROM = "recordHistoryFrom"
            const val KEY_TO = "recordHistoryTo"

            fun parseDate(text: String?): LocalDate? =
                try {
                    text?.let(LocalDate::parse)
                } catch (_: DateTimeException) {
                    null
                }
        }
    }
