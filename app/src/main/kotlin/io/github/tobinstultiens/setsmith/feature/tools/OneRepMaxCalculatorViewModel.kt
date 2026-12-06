package io.github.tobinstultiens.setsmith.feature.tools

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.DropChains
import io.github.tobinstultiens.setsmith.core.domain.calc.OneRepMaxCalculator
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCounting
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.navigation.OneRepMaxCalculatorKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Drives the 1RM calculator (TLS-02) of one exercise: a weight and reps give the estimated 1RM and the table of
 * 2RM to 15RM (`OneRepMaxCalculator`, the formulas of the estimated records). The inputs, the chosen row and the
 * reps of the set to add are kept in [SavedStateHandle], so they survive rotation and the app being killed; so does
 * the message about an added set until it has been shown. The fields start with the weight and reps of the set the
 * training screen had selected (for a selected drop, its set), otherwise of the day's last done set that is not a drop,
 * otherwise empty.
 */
@HiltViewModel(assistedFactory = OneRepMaxCalculatorViewModel.Factory::class)
class OneRepMaxCalculatorViewModel
    @AssistedInject
    constructor(
        @Assisted private val key: OneRepMaxCalculatorKey,
        private val savedState: SavedStateHandle,
        private val settings: SettingsRepository,
        private val exercises: ExerciseRepository,
        private val workouts: WorkoutRepository,
        private val saveSet: SaveSetUseCase,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(key: OneRepMaxCalculatorKey): OneRepMaxCalculatorViewModel
        }

        private val date = LocalDate.parse(key.date)

        // Null until the fields have been pre-filled (or restored).
        private val weight = savedState.getStateFlow<Double?>(KEY_WEIGHT, null)
        private val reps = savedState.getStateFlow(KEY_REPS, 0)
        private val selectedReps = savedState.getStateFlow<Int?>(KEY_SELECTED, null)
        private val addReps = savedState.getStateFlow(KEY_ADD_REPS, 0)
        private val addedMessage = AddedSetMessage(savedState, KEY_ADDED)

        private val exercise = observeCalculatorExercise(key.exerciseId, exercises, settings)

        init {
            if (savedState.get<Double>(KEY_WEIGHT) == null) viewModelScope.launch { prefill() }
        }

        private suspend fun prefill() {
            val unit = exercise.first().unitSystem
            val day = workouts.observeSetsOn(date, key.exerciseId).first()
            val selected = key.setId?.let { workouts.getSet(it) }?.takeIf { it.exerciseId == key.exerciseId }
            val source =
                // A selected drop gives way to its set: the calculator never starts from a drop (EFF-03).
                selected?.let { DropChains.dropParentFor(it, day) }?.takeUnless { it.isDrop }
                    // The day's last done set that may hold a best: never a drop or a planned set (EFF-01, EFF-03).
                    ?: SetCounting.bests(day).lastOrNull()
            // Do not overwrite what the user managed to type meanwhile.
            if (savedState.get<Double>(KEY_WEIGHT) != null) return
            savedState[KEY_WEIGHT] = source?.let { UnitConverter.toDisplayWeight(it.weightKg, unit) } ?: 0.0
            savedState[KEY_REPS] = source?.reps?.coerceAtMost(OneRepMaxCalculator.MAX_REPS) ?: 0
        }

        val uiState: StateFlow<OneRepMaxCalculatorUiState> =
            combine(
                combine(weight, reps, selectedReps, addReps, ::Inputs),
                combine(
                    exercise,
                    settings.calculatorRounding,
                    exercise.weightIncrement(settings),
                    addedMessage.flow,
                    ::Surroundings,
                ),
            ) { inputs, around -> stateFor(inputs, around) }
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    OneRepMaxCalculatorUiState(),
                )

        private class Inputs(
            val weight: Double?,
            val reps: Int,
            val selectedReps: Int?,
            val addReps: Int,
        )

        private class Surroundings(
            val exercise: CalculatorExercise,
            val rounding: RoundingStep,
            val increment: Double,
            val added: AddedSetUi?,
        )

        private fun stateFor(
            inputs: Inputs,
            around: Surroundings,
        ): OneRepMaxCalculatorUiState {
            val weight = inputs.weight ?: 0.0
            val result = OneRepMaxCalculator.result(weight, inputs.reps, around.rounding)
            val selectedWeight =
                inputs.selectedReps?.let { rowReps ->
                    if (rowReps == 1) result?.oneRepMax else result?.table?.firstOrNull { it.reps == rowReps }?.weightKg
                }
            return OneRepMaxCalculatorUiState(
                isLoading = inputs.weight == null || around.exercise.type == null,
                exerciseName = around.exercise.name,
                unitSystem = around.exercise.unitSystem,
                weightIncrement = around.increment,
                weight = weight,
                reps = inputs.reps,
                rounding = around.rounding,
                result = result,
                selectedReps = inputs.selectedReps,
                selectedWeight = selectedWeight,
                addReps = inputs.addReps,
                canAddSets = around.exercise.canAddSets,
                canAdd = around.exercise.canAddSets && (selectedWeight ?: 0.0) > 0.0 && inputs.addReps > 0,
                added = around.added,
            )
        }

        /** The weight field changed to [value], a number in the exercise's unit. */
        fun onWeightChange(value: Double) {
            savedState[KEY_WEIGHT] = value.coerceAtLeast(0.0)
        }

        /** The reps field changed to [value]; reps are whole numbers, up to `OneRepMaxCalculator.MAX_REPS`. */
        fun onRepsChange(value: Double) {
            savedState[KEY_REPS] = value.roundToInt().coerceIn(0, OneRepMaxCalculator.MAX_REPS)
        }

        /** The rounding choice changed; it is stored and shared with the set calculator. */
        fun onRoundingChange(rounding: RoundingStep) {
            viewModelScope.launch { settings.setCalculatorRounding(rounding) }
        }

        /** The row of [rowReps] RM (1 for the estimated 1RM) was tapped: chooses it, or unchooses it if it was. */
        fun onRowClick(rowReps: Int) {
            savedState[KEY_SELECTED] = if (selectedReps.value == rowReps) null else rowReps
        }

        /** The reps of the set to add changed to [value]. */
        fun onAddRepsChange(value: Double) {
            savedState[KEY_ADD_REPS] = value.roundToInt().coerceIn(0, MAX_ADD_REPS)
        }

        /**
         * Adds the chosen row as a set of the exercise on the day the training screen is open on, with the reps
         * typed for it. The calculator stays as it is, so several sets can be added in a row.
         */
        fun onAddToWorkout() {
            val state = uiState.value
            val chosenWeight = state.selectedWeight
            if (!state.canAdd || chosenWeight == null) return
            viewModelScope.launch {
                val stored = exercises.getExercise(key.exerciseId) ?: return@launch
                saveSet
                    .addCalculatedSet(
                        stored,
                        date,
                        state.unitSystem,
                        chosenWeight,
                        state.addReps,
                        settings.trackPersonalRecords.first(),
                    )?.let(addedMessage::show)
            }
        }

        /** The message about the added set is on screen: clears it so a rotation does not show it again. */
        fun onAddedShown() = addedMessage.clear()

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
            const val MAX_ADD_REPS = 999
            const val KEY_WEIGHT = "oneRepMaxWeight"
            const val KEY_REPS = "oneRepMaxReps"
            const val KEY_SELECTED = "oneRepMaxSelected"
            const val KEY_ADD_REPS = "oneRepMaxAddReps"
            const val KEY_ADDED = "oneRepMaxAdded"
        }
    }
