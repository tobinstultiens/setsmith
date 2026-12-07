package io.github.tobinstultiens.setsmith.feature.log.training

import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedSetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightSuggestion
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightSuggestions
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import java.time.LocalDate

/**
 * What "Suggest the next weight" (EFF-05) needs besides the form: whether the setting is on ([isOn]) and the sets of
 * the exercise's most recent workout before the day ([previousWorkout], done sets without drops, in their order).
 */
internal data class SuggestionInputs(
    val isOn: Boolean = false,
    val previousWorkout: List<WorkoutSet> = emptyList(),
)

/**
 * The inputs of the suggestion for [exerciseId] on [date]: the setting, and the previous workout, read once each time
 * the screen's state is collected (`PredefinedSetRules.previousWorkout` over the latest page of the history, which
 * holds done sets only).
 */
internal fun suggestionInputs(
    exerciseId: Long,
    date: LocalDate,
    settings: SettingsRepository,
    history: ExerciseHistoryRepository,
): Flow<SuggestionInputs> =
    combine(
        settings.suggestNextWeight,
        flow {
            val page = history.getHistoryPage(exerciseId, before = date, limit = 1)
            emit(PredefinedSetRules.previousWorkout(page.flatMap { it.sets }, date))
        },
        ::SuggestionInputs,
    )

/**
 * This state with the suggested weight of the set the form is for (EFF-05): the selected set, else the planned set the
 * form stands on, when it is not a drop and has a planned rep range, the setting is on, the exercise logs a weight and
 * the form is not in the drop state. The rule is [WeightSuggestions.suggest], with the set's number among the day's sets
 * without drops, the exercise's own weight step and [appStep], the app's step for the exercise's unit. A suggestion
 * equal to the weight in the form is none: the chip goes once it is tapped and comes back when the weight is changed.
 */
internal fun TrainingUiState.withSuggestion(
    exercise: Exercise?,
    appStep: Double,
    inputs: SuggestionInputs,
): TrainingUiState {
    val suggestion = suggestionFor(exercise, appStep, inputs)
    return if (suggestion == null || suggestion.weight == weight) this else copy(suggestion = suggestion)
}

/** The suggestion of [withSuggestion] before it is compared with the form's weight, or null where none is offered. */
private fun TrainingUiState.suggestionFor(
    exercise: Exercise?,
    appStep: Double,
    inputs: SuggestionInputs,
): WeightSuggestion? {
    val offered = inputs.isOn && exercise?.type?.hasWeight == true && drop.active == null
    val formSetId = selectedSetId ?: standingSetId
    val numbered = sets.firstOrNull { it.set.id == formSetId }?.takeIf { offered && !it.isDrop }
    val range = numbered?.set?.plan?.range ?: return null
    return WeightSuggestions.suggest(
        bottom = range.min,
        top = range.max,
        setNumber = numbered.number,
        previousWorkout = inputs.previousWorkout,
        unit = unitSystem,
        exerciseStepKg = exercise?.weightIncrementKg,
        appStep = appStep,
    )
}
