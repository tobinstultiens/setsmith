package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.calc.SetValidation
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Drives the training screen of one exercise on one day. Every change to the sets is written at once; the
 * typed-but-unsaved field values and the selected set are kept in [SavedStateHandle] so they survive rotation
 * and the app being killed. Weights are held in kilograms and converted for the fields, so a unit switch never
 * changes what was typed.
 */
@HiltViewModel(assistedFactory = TrainingViewModel.Factory::class)
class TrainingViewModel
    @AssistedInject
    constructor(
        @Assisted key: TrainingKey,
        private val savedState: SavedStateHandle,
        private val settings: SettingsRepository,
        private val workouts: WorkoutRepository,
        private val exercises: ExerciseRepository,
        private val getInitialValues: GetInitialSetValuesUseCase,
        private val saveSet: SaveSetUseCase,
        private val updateSet: UpdateSetUseCase,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(key: TrainingKey): TrainingViewModel
        }

        private val exerciseId = key.exerciseId
        private val date = LocalDate.parse(key.date)

        // Null until the fields have been pre-filled (or restored).
        private val weightKg = savedState.getStateFlow<Double?>(KEY_WEIGHT_KG, null)
        private val reps = savedState.getStateFlow<Int?>(KEY_REPS, null)
        private val selectedSetId = savedState.getStateFlow<Long?>(KEY_SELECTED_SET, null)
        private val isConfirmingDelete = MutableStateFlow(false)

        private val unitSystem =
            settings.unitSystem.stateIn(viewModelScope, SharingStarted.Eagerly, UnitSystem.Default)

        init {
            if (savedState.get<Double>(KEY_WEIGHT_KG) == null) {
                viewModelScope.launch {
                    val initial = getInitialValues(exerciseId, date)
                    // Do not overwrite what the user managed to type meanwhile.
                    if (savedState.get<Double>(KEY_WEIGHT_KG) == null) setFields(initial)
                }
            }
        }

        @OptIn(ExperimentalCoroutinesApi::class)
        val uiState: StateFlow<TrainingUiState> =
            combine(
                combine(exercises.observeExercises(), workouts.observeSetsOn(date, exerciseId), ::Pair),
                combine(unitSystem, unitSystem.flatMapLatest { settings.weightIncrement(it) }, ::Pair),
                combine(weightKg, reps, selectedSetId, isConfirmingDelete, ::FieldState),
            ) { (allExercises, sets), (units, increment), fields ->
                stateFor(allExercises.firstOrNull { it.id == exerciseId }, date, sets, units, increment, fields)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrainingUiState())

        private val currentValues: SetValues get() = SetValues(weightKg.value ?: 0.0, reps.value ?: 0)

        private fun setFields(values: SetValues) {
            savedState[KEY_WEIGHT_KG] = values.weightKg
            savedState[KEY_REPS] = values.reps
        }

        /** The weight field changed to [weight], in the unit the screen shows. */
        fun onWeightChange(weight: Double) {
            savedState[KEY_WEIGHT_KG] =
                UnitConverter.storedAfterEdit(weightKg.value ?: 0.0, weight, unitSystem.value)
        }

        /** The reps field changed to [value]; reps are whole numbers. */
        fun onRepsChange(value: Double) {
            savedState[KEY_REPS] = value.roundToInt().coerceAtLeast(0)
        }

        /** Adds the field values as a new set after the day's sets; the fields keep their values. */
        fun onSaveClick() {
            val values = currentValues
            viewModelScope.launch {
                val exercise = exercises.getExercise(exerciseId) ?: return@launch
                saveSet(exercise, date, values)
            }
        }

        /** Writes the field values to the selected set and deselects it. */
        fun onUpdateClick() {
            val id = selectedSetId.value ?: return
            val values = currentValues
            viewModelScope.launch {
                val exercise = exercises.getExercise(exerciseId) ?: return@launch
                updateSet(exercise, id, values)
                savedState[KEY_SELECTED_SET] = null
            }
        }

        /** Empties the fields. */
        fun onClearClick() = setFields(SetValues.Empty)

        /** Selects the set and loads its values into the fields, or deselects it if it already is selected. */
        fun onSetClick(setId: Long) {
            if (selectedSetId.value == setId) {
                savedState[KEY_SELECTED_SET] = null
                return
            }
            viewModelScope.launch {
                val set = workouts.getSet(setId) ?: return@launch
                setFields(SetValues(set.weightKg, set.reps))
                savedState[KEY_SELECTED_SET] = setId
            }
        }

        /** Asks to confirm deleting the selected set. */
        fun onDeleteClick() {
            if (selectedSetId.value != null) isConfirmingDelete.value = true
        }

        fun onDeleteDismiss() {
            isConfirmingDelete.value = false
        }

        /** Deletes the selected set; the fields keep their values. */
        fun onDeleteConfirm() {
            isConfirmingDelete.value = false
            val id = selectedSetId.value ?: return
            savedState[KEY_SELECTED_SET] = null
            viewModelScope.launch { workouts.deleteSet(id) }
        }

        private companion object {
            const val KEY_WEIGHT_KG = "weightKg"
            const val KEY_REPS = "reps"
            const val KEY_SELECTED_SET = "selectedSet"
        }
    }

private data class FieldState(
    val weightKg: Double?,
    val reps: Int?,
    val selectedSetId: Long?,
    val isConfirmingDelete: Boolean,
)

/** Builds what the screen shows from the stored data and the field values; the rules come from domain. */
private fun stateFor(
    exercise: Exercise?,
    date: LocalDate,
    sets: List<WorkoutSet>,
    units: UnitSystem,
    increment: Double,
    fields: FieldState,
): TrainingUiState {
    val numbered = sets.mapIndexed { index, set -> NumberedSet(index + 1, set) }
    val selected = fields.selectedSetId?.takeIf { id -> sets.any { it.id == id } }
    val values = SetValues(fields.weightKg ?: 0.0, fields.reps ?: 0)
    val canSave =
        exercise != null &&
            SetValidation.validate(
                exercise.type,
                WorkoutSet(
                    exerciseId = exercise.id,
                    date = date,
                    weightKg = values.weightKg,
                    reps = values.reps,
                ),
            ) == null
    return TrainingUiState(
        isLoading = fields.weightKg == null || exercise == null,
        exerciseName = exercise?.name.orEmpty(),
        exerciseType = exercise?.type,
        unitSystem = units,
        weightIncrement = increment,
        weight = UnitConverter.toDisplayWeight(values.weightKg, units),
        reps = values.reps,
        sets = numbered,
        selectedSetId = selected,
        canSave = canSave,
        isConfirmingDelete = fields.isConfirmingDelete && selected != null,
    )
}
