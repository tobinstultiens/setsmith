package io.github.tobinstultiens.setsmith.feature.tools

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.CalculatorMaximum
import io.github.tobinstultiens.setsmith.core.domain.calc.PercentageRow
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCalculator
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.navigation.SetCalculatorKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Drives the set calculator (TLS-02) of one exercise: a maximum and the weights of 50% to 100% of it and of one
 * custom percentage (`SetCalculator`). The maximum is typed or filled with one tap from the exercise's best
 * estimated 1RM or its heaviest weight, both over its whole history (`CalculatorMaximum`); it starts as the best
 * estimate when there is one. The inputs and the chosen row are kept in [SavedStateHandle], so they survive
 * rotation and the app being killed; so does the message about an added set until it has been shown.
 */
@HiltViewModel(assistedFactory = SetCalculatorViewModel.Factory::class)
class SetCalculatorViewModel
    @AssistedInject
    constructor(
        @Assisted private val key: SetCalculatorKey,
        private val savedState: SavedStateHandle,
        private val settings: SettingsRepository,
        private val exercises: ExerciseRepository,
        private val saveSet: SaveSetUseCase,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(key: SetCalculatorKey): SetCalculatorViewModel
        }

        private val date = LocalDate.parse(key.date)

        // Null until the maximum has been pre-filled (or restored).
        private val maximum = savedState.getStateFlow<Double?>(KEY_MAXIMUM, null)
        private val customPercent = savedState.getStateFlow(KEY_CUSTOM_PERCENT, 0.0)
        private val selectedRow = savedState.getStateFlow<String?>(KEY_SELECTED, null)
        private val addReps = savedState.getStateFlow(KEY_ADD_REPS, 0)
        private val addedMessage = AddedSetMessage(savedState, KEY_ADDED)

        // The exercise's logged sets, null until read; read again after a set was added.
        private val history = MutableStateFlow<List<WorkoutSet>?>(null)

        private val exercise = observeCalculatorExercise(key.exerciseId, exercises, settings)

        init {
            viewModelScope.launch {
                history.value = exercises.getLoggedSets(key.exerciseId)
                if (savedState.get<Double>(KEY_MAXIMUM) == null) prefill()
            }
        }

        private suspend fun prefill() {
            val unit = exercise.first().unitSystem
            val best = bestEstimate(history.value.orEmpty(), settings.recordRepCap.first(), unit)
            // Do not overwrite what the user managed to type meanwhile.
            if (savedState.get<Double>(KEY_MAXIMUM) == null) savedState[KEY_MAXIMUM] = best ?: 0.0
        }

        @OptIn(ExperimentalCoroutinesApi::class)
        val uiState: StateFlow<SetCalculatorUiState> =
            combine(
                combine(maximum, customPercent, selectedRow, addReps, ::Inputs),
                combine(
                    combine(exercise, history, settings.recordRepCap, ::Sources),
                    combine(
                        settings.calculatorRounding,
                        exercise.flatMapLatest { settings.weightIncrement(it.unitSystem) },
                        addedMessage.flow,
                        ::Settled,
                    ),
                    ::Pair,
                ),
            ) { inputs, (sources, settled) -> stateFor(inputs, sources, settled) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SetCalculatorUiState())

        private class Inputs(
            val maximum: Double?,
            val customPercent: Double,
            val selectedRow: String?,
            val addReps: Int,
        )

        private class Sources(
            val exercise: CalculatorExercise,
            val history: List<WorkoutSet>?,
            val repCap: Int,
        )

        private class Settled(
            val rounding: RoundingStep,
            val increment: Double,
            val added: AddedSetUi?,
        )

        private fun stateFor(
            inputs: Inputs,
            sources: Sources,
            settled: Settled,
        ): SetCalculatorUiState {
            val unit = sources.exercise.unitSystem
            val max = inputs.maximum ?: 0.0
            val rows = SetCalculator.rows(max, settled.rounding)
            val isCustomValid = SetCalculator.isValidCustomPercent(inputs.customPercent)
            val customRow = customRow(max, inputs.customPercent, settled.rounding)
            val selectedWeight = selectedWeight(inputs.selectedRow, rows, customRow)
            val history = sources.history
            return SetCalculatorUiState(
                isLoading = inputs.maximum == null || history == null || sources.exercise.type == null,
                exerciseName = sources.exercise.name,
                unitSystem = unit,
                weightIncrement = settled.increment,
                maximum = max,
                bestEstimate = history?.let { bestEstimate(it, sources.repCap, unit) },
                heaviest =
                    history
                        ?.let(CalculatorMaximum::heaviestWeightKg)
                        ?.let { UnitConverter.toDisplayWeight(it, unit) },
                rounding = settled.rounding,
                rows = rows,
                customPercent = inputs.customPercent,
                customRow = customRow,
                isCustomInvalid = inputs.customPercent > 0.0 && !isCustomValid,
                selectedRow = inputs.selectedRow,
                selectedWeight = selectedWeight,
                addReps = inputs.addReps,
                canAddSets = sources.exercise.canAddSets,
                canAdd = sources.exercise.canAddSets && (selectedWeight ?: 0.0) > 0.0 && inputs.addReps > 0,
                added = settled.added,
            )
        }

        private fun customRow(
            maximum: Double,
            percent: Double,
            rounding: RoundingStep,
        ): PercentageRow? =
            if (maximum > 0.0 && SetCalculator.isValidCustomPercent(percent)) {
                PercentageRow(percent, SetCalculator.weightAt(maximum, percent, rounding))
            } else {
                null
            }

        private fun selectedWeight(
            selected: String?,
            rows: List<PercentageRow>,
            customRow: PercentageRow?,
        ): Double? =
            when (selected) {
                null -> null
                SetCalculatorRows.CUSTOM -> customRow?.weight
                else -> rows.firstOrNull { SetCalculatorRows.standard(it.percent) == selected }?.weight
            }

        private fun bestEstimate(
            sets: List<WorkoutSet>,
            repCap: Int,
            unit: UnitSystem,
        ): Double? =
            CalculatorMaximum
                .bestEstimatedOneRepMaxKg(sets, repCap)
                ?.let { UnitConverter.toDisplayWeight(it, unit) }

        /** The maximum field changed to [value], a number in the exercise's unit. */
        fun onMaximumChange(value: Double) {
            savedState[KEY_MAXIMUM] = value.coerceAtLeast(0.0)
        }

        /** Fills the maximum with the best estimated 1RM of the exercise, if it has one. */
        fun onUseBestEstimate() {
            uiState.value.bestEstimate?.let { savedState[KEY_MAXIMUM] = it }
        }

        /** Fills the maximum with the heaviest weight lifted for the exercise, if it has one. */
        fun onUseHeaviest() {
            uiState.value.heaviest?.let { savedState[KEY_MAXIMUM] = it }
        }

        /** The custom percentage field changed to [value]; a value outside 1 to 200 is kept and flagged. */
        fun onCustomPercentChange(value: Double) {
            savedState[KEY_CUSTOM_PERCENT] = value.coerceAtLeast(0.0)
        }

        /** The rounding choice changed; it is stored and shared with the 1RM calculator. */
        fun onRoundingChange(rounding: RoundingStep) {
            viewModelScope.launch { settings.setCalculatorRounding(rounding) }
        }

        /** The row with the id [row] ([SetCalculatorRows]) was tapped: chooses it, or unchooses it if it was. */
        fun onRowClick(row: String) {
            savedState[KEY_SELECTED] = if (selectedRow.value == row) null else row
        }

        /** The reps of the set to add changed to [value]. */
        fun onAddRepsChange(value: Double) {
            savedState[KEY_ADD_REPS] = value.roundToInt().coerceIn(0, MAX_ADD_REPS)
        }

        /**
         * Adds the chosen row as a set of the exercise on the day the training screen is open on, with the reps
         * typed for it. The calculator stays as it is, so several sets can be added in a row; the maximum offered
         * from the history is read again, as the new set may raise it.
         */
        fun onAddToWorkout() {
            val state = uiState.value
            val chosenWeight = state.selectedWeight
            if (!state.canAdd || chosenWeight == null) return
            viewModelScope.launch {
                val stored = exercises.getExercise(key.exerciseId) ?: return@launch
                val added =
                    saveSet.addCalculatedSet(
                        stored,
                        date,
                        state.unitSystem,
                        chosenWeight,
                        state.addReps,
                        settings.trackPersonalRecords.first(),
                    )
                if (added != null) {
                    addedMessage.show(added)
                    history.value = exercises.getLoggedSets(key.exerciseId)
                }
            }
        }

        /** The message about the added set is on screen: clears it so a rotation does not show it again. */
        fun onAddedShown() = addedMessage.clear()

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
            const val MAX_ADD_REPS = 999
            const val KEY_MAXIMUM = "setCalculatorMaximum"
            const val KEY_CUSTOM_PERCENT = "setCalculatorCustomPercent"
            const val KEY_SELECTED = "setCalculatorSelected"
            const val KEY_ADD_REPS = "setCalculatorAddReps"
            const val KEY_ADDED = "setCalculatorAdded"
        }
    }
