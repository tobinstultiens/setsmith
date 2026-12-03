package io.github.tobinstultiens.setsmith.feature.progress.records

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.navigation.RecordsKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Drives the records screen of one weight-and-reps exercise (PRG-02): the actual and the estimated records of its
 * logged sets, limited to a date range that is kept in [SavedStateHandle] (so it survives rotation and the app
 * being killed). The records are calculated in `PersonalRecords`; this class only picks the sets and hands the
 * results to the screen. The trophies on the set rows are not limited by the range, they always consider the
 * whole history.
 */
@HiltViewModel(assistedFactory = RecordsViewModel.Factory::class)
class RecordsViewModel
    @AssistedInject
    constructor(
        @Assisted key: RecordsKey,
        private val savedState: SavedStateHandle,
        settings: SettingsRepository,
        private val exercises: ExerciseRepository,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(key: RecordsKey): RecordsViewModel
        }

        private val exerciseId = key.exerciseId

        // Null until the sets are read.
        private val loaded = MutableStateFlow<List<WorkoutSet>?>(null)
        private val start = savedState.getStateFlow<String?>(KEY_START, null)
        private val end = savedState.getStateFlow<String?>(KEY_END, null)

        init {
            viewModelScope.launch { loaded.value = exercises.getLoggedSets(exerciseId) }
        }

        val uiState: StateFlow<RecordsUiState> =
            combine(
                combine(loaded, exercises.observeExercises(), ::Pair),
                combine(start, end, ::Pair),
                combine(settings.unitSystem, settings.recordRepCap, ::Pair),
            ) { (sets, allExercises), (from, to), (appSystem, repCap) ->
                val exercise = allExercises.firstOrNull { it.id == exerciseId }
                val fromDate = from?.let(LocalDate::parse)
                val toDate = to?.let(LocalDate::parse)
                val inRange = PersonalRecords.inRange(sets.orEmpty(), fromDate, toDate)
                RecordsUiState(
                    isLoading = sets == null || exercise == null,
                    exerciseName = exercise?.name.orEmpty(),
                    unitSystem =
                        WeightUnitRules.resolve(exercise?.weightUnit ?: ExerciseWeightUnit.APP_DEFAULT, appSystem),
                    start = fromDate,
                    end = toDate,
                    repCap = repCap,
                    actual = PersonalRecords.actualRecords(inRange),
                    estimated = PersonalRecords.estimatedRecords(inRange, repCap),
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), RecordsUiState())

        /** The first date counted changed; null removes the limit. */
        fun onStartChange(date: LocalDate?) {
            savedState[KEY_START] = date?.toString()
        }

        /** The last date counted changed; null removes the limit. */
        fun onEndChange(date: LocalDate?) {
            savedState[KEY_END] = date?.toString()
        }

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
            const val KEY_START = "recordsStart"
            const val KEY_END = "recordsEnd"
        }
    }
