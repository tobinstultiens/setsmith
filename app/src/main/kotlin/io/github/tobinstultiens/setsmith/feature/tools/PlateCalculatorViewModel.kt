package io.github.tobinstultiens.setsmith.feature.tools

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.BarWeight
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateCalculator
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateRules
import io.github.tobinstultiens.setsmith.core.domain.model.Plate
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.PlateRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.navigation.PlateCalculatorKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Drives the plate calculator (TLS-03): a target weight and a bar give the plates for each side (`PlateCalculator`,
 * with the plates of the unit the weights are in). With an exercise (opened from its training screen) the unit is the
 * exercise's and the bar is its own bar if it has one, else the default bar of that unit; without one, the app's unit
 * and its default bar. The target and a typed bar are kept in [SavedStateHandle], so they survive rotation and the app
 * being killed; the target starts with the weight the training screen had.
 */
@HiltViewModel(assistedFactory = PlateCalculatorViewModel.Factory::class)
class PlateCalculatorViewModel
    @AssistedInject
    constructor(
        @Assisted private val key: PlateCalculatorKey,
        private val savedState: SavedStateHandle,
        private val settings: SettingsRepository,
        private val exercises: ExerciseRepository,
        private val plates: PlateRepository,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(key: PlateCalculatorKey): PlateCalculatorViewModel
        }

        private val target = savedState.getStateFlow(KEY_TARGET, (key.target ?: 0.0).coerceIn(0.0, MAX_TARGET))

        // Null while the bar comes from the exercise or the default.
        private val typedBar = savedState.getStateFlow<Double?>(KEY_BAR, null)

        private val exercise: Flow<CalculatorExercise> =
            if (key.exerciseId == null) {
                settings.unitSystem.map { CalculatorExercise(unitSystem = it) }
            } else {
                observeCalculatorExercise(key.exerciseId, exercises, settings)
            }

        @OptIn(ExperimentalCoroutinesApi::class)
        private val defaultBar: Flow<Double> = exercise.flatMapLatest { settings.defaultBarWeight(it.unitSystem) }

        val uiState: StateFlow<PlateCalculatorUiState> =
            combine(
                combine(target, typedBar, ::Pair),
                exercise,
                combine(defaultBar, exercise.weightIncrement(settings), ::Pair),
                plates.observePlates(),
            ) { (target, typed), exercise, (defaultBar, increment), all ->
                stateFor(target, typed, exercise, defaultBar, increment, all)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), PlateCalculatorUiState())

        @Suppress("LongParameterList") // The parts of the state, each from its own flow.
        private fun stateFor(
            target: Double,
            typed: Double?,
            exercise: CalculatorExercise,
            defaultBar: Double,
            increment: Double,
            all: List<Plate>,
        ): PlateCalculatorUiState {
            val unit = exercise.unitSystem
            val hasExercise = key.exerciseId != null && exercise.type != null
            val ownBar = exercise.barWeightKg.takeIf { hasExercise }
            val resolved = BarWeight.resolve(ownBar, unit, defaultBar)
            val isTyped = typed != null && PlateRules.hundredths(typed) != PlateRules.hundredths(resolved)
            val bar = if (isTyped) checkNotNull(typed) else resolved
            val unitPlates = PlateRules.listed(all, unit)
            return PlateCalculatorUiState(
                isLoading = false,
                exerciseName = exercise.name.takeIf { hasExercise },
                unitSystem = unit,
                weightIncrement = increment,
                target = target,
                bar = bar,
                barSource =
                    when {
                        isTyped -> BarSource.TYPED
                        ownBar != null -> BarSource.EXERCISE
                        else -> BarSource.DEFAULT
                    },
                defaultBar = defaultBar,
                canSaveBar = hasExercise && isTyped && BarWeight.isValid(bar),
                canResetBar = isTyped || ownBar != null,
                result = PlateCalculator.calculate(target, bar, unitPlates),
                heaviestPlate = unitPlates.maxOfOrNull { it.weight } ?: 0.0,
                hasUsablePlates = unitPlates.any { it.perSide > 0 },
            )
        }

        /** The target field changed to [value], a number in the unit shown. */
        fun onTargetChange(value: Double) {
            savedState[KEY_TARGET] = value.coerceIn(0.0, MAX_TARGET)
        }

        /** The bar field changed to [value]: used here until it is stored for the exercise or reset. */
        fun onBarChange(value: Double) {
            savedState[KEY_BAR] = value.coerceIn(0.0, BarWeight.MAX_WEIGHT)
        }

        /** Stores the bar shown as the exercise's own bar ("Use for this exercise"); only that exercise changes. */
        fun onUseBarForExercise() {
            val state = uiState.value
            val exerciseId = key.exerciseId
            if (!state.canSaveBar || exerciseId == null) return
            viewModelScope.launch {
                if (exercises.setBarWeight(exerciseId, BarWeight.toStored(state.bar, state.unitSystem))) {
                    savedState[KEY_BAR] = null
                }
            }
        }

        /** Goes back to the default bar: drops a typed bar and the exercise's own bar. */
        fun onUseDefaultBar() {
            savedState[KEY_BAR] = null
            val exerciseId = key.exerciseId ?: return
            viewModelScope.launch {
                val stored = exercises.getExercise(exerciseId)
                if (stored?.barWeightKg != null) exercises.setBarWeight(exerciseId, null)
            }
        }

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
            const val MAX_TARGET = PlateCalculator.MAX_TARGET
            const val KEY_TARGET = "plateTarget"
            const val KEY_BAR = "plateBar"
        }
    }
