package io.github.tobinstultiens.setsmith.feature.tools

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseIncrement
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/**
 * The exercise a calculator was opened for, as the screens need it: its [name], its [type] (null while it is
 * unknown) and the [unitSystem] whose weight unit its weights are shown and entered in
 * (`WeightUnitRules.resolve`). Both calculators calculate on the number shown in that unit and never convert.
 * [weightIncrementKg] is the exercise's own weight increment (EXR-03), null when it has none; [barWeightKg] its own
 * bar weight for the plate calculator (TLS-03), null for the default bar.
 */
data class CalculatorExercise(
    val name: String = "",
    val type: ExerciseType? = null,
    val unitSystem: UnitSystem = UnitSystem.Default,
    val weightIncrementKg: Double? = null,
    val barWeightKg: Double? = null,
) {
    /** Whether sets can be added to the workout: only exercises that record weight and reps. */
    val canAddSets: Boolean get() = type == ExerciseType.WEIGHT_AND_REPS
}

/** The exercise [exerciseId] with its unit, following changes to the exercise and to the app's unit system. */
internal fun observeCalculatorExercise(
    exerciseId: Long,
    exercises: ExerciseRepository,
    settings: SettingsRepository,
): Flow<CalculatorExercise> =
    combine(exercises.observeExercises(), settings.unitSystem) { all, appSystem ->
        val exercise = all.firstOrNull { it.id == exerciseId }
        CalculatorExercise(
            name = exercise?.name.orEmpty(),
            type = exercise?.type,
            unitSystem = WeightUnitRules.resolve(exercise?.weightUnit ?: ExerciseWeightUnit.APP_DEFAULT, appSystem),
            weightIncrementKg = exercise?.weightIncrementKg,
            barWeightKg = exercise?.barWeightKg,
        )
    }

/**
 * The step of a calculator's weight stepper: the exercise's own increment, else the app's for the exercise's unit
 * (`ExerciseIncrement.resolve`, EXR-03).
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<CalculatorExercise>.weightIncrement(settings: SettingsRepository): Flow<Double> =
    flatMapLatest { exercise ->
        settings.weightIncrement(exercise.unitSystem).map { app ->
            ExerciseIncrement.resolve(exercise.weightIncrementKg, exercise.unitSystem, app)
        }
    }

/**
 * A set the calculator has just added to the workout, for the message "Set added". [weight] is the number that was
 * chosen, in the exercise's unit; [isNewRecord] when the set became a personal record (and the user tracks them).
 */
data class AddedSetUi(
    val weight: Double,
    val reps: Int,
    val isNewRecord: Boolean,
)

/**
 * Keeps the message about the last added set in the [SavedStateHandle] under [key], so it is part of the state, is
 * restored with it and is cleared when the screen has shown it (a rotation then does not show it again).
 */
internal class AddedSetMessage(
    private val savedState: SavedStateHandle,
    private val key: String,
) {
    val flow: Flow<AddedSetUi?> =
        savedState.getStateFlow<String?>(key, null).map { encoded ->
            encoded?.split(SEPARATOR)?.let { AddedSetUi(it[0].toDouble(), it[1].toInt(), it[2].toBoolean()) }
        }

    fun show(added: AddedSetUi) {
        savedState[key] = listOf(added.weight, added.reps, added.isNewRecord).joinToString(SEPARATOR)
    }

    fun clear() {
        savedState[key] = null
    }

    private companion object {
        const val SEPARATOR = "|"
    }
}

/**
 * Adds a set of [exercise] with the chosen [weight] (a number in [unitSystem]'s weight unit) and [reps] to the
 * workout of [date] through [SaveSetUseCase], after the sets the exercise already has that day. Only here is the
 * number converted to kilograms, with the entering rule of `UnitConverter`, so the Track tab shows the number that
 * was chosen. Null when the values are not allowed; nothing is stored then.
 */
internal suspend fun SaveSetUseCase.addCalculatedSet(
    exercise: Exercise,
    date: LocalDate,
    unitSystem: UnitSystem,
    weight: Double,
    reps: Int,
    trackRecords: Boolean,
): AddedSetUi? {
    val values = SetValues(weightKg = UnitConverter.toStoredKilograms(weight, unitSystem), reps = reps)
    return when (val result = this(exercise, date, values)) {
        is SaveSetResult.Saved -> AddedSetUi(weight, reps, result.isNewRecord && trackRecords)
        else -> null
    }
}
