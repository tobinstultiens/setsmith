package io.github.tobinstultiens.setsmith.feature.progress.goals

import io.github.tobinstultiens.setsmith.core.domain.calc.GoalCurrent
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalError
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalMeasure
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalProgress
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.time.LocalDate

/**
 * What the goals screen (PRG-07) shows: the goals in their order, and at most one of the add/change form, the panel
 * behind a goal's current value and the delete confirmation.
 */
data class GoalsUiState(
    val isLoading: Boolean = true,
    val rows: List<GoalRow> = emptyList(),
    val form: GoalFormState? = null,
    val panel: GoalRow? = null,
    val deleting: GoalRow? = null,
)

/**
 * One goal as listed: [progress] holds the current value and the target in the units they are shown in ([weightUnit]
 * for weights and volumes, [distanceUnit] for distances); [current] is what the current value comes from, null
 * without sets in the goal's dates.
 */
data class GoalRow(
    val id: Long,
    val exerciseName: String,
    val exerciseType: ExerciseType,
    val type: GoalType,
    val start: LocalDate?,
    val end: LocalDate?,
    val weightUnit: UnitSystem,
    val distanceUnit: DistanceUnit,
    val current: GoalCurrent?,
    val progress: GoalProgress,
)

/**
 * The open add or change form. [exerciseId] is null until an exercise is picked. [types] are the goal types the
 * exercise can have ([GoalType.forType]); empty when it can have none ([noGoalPossible]). [target] is in the units it
 * is entered in: the exercise's weight unit, [distanceUnit], whole reps; [targetSeconds] for a time goal.
 * [targetError] is shown once a save was tried; [datesError] at once. [refused] says the last save stored nothing.
 */
data class GoalFormState(
    val isNew: Boolean,
    val exerciseId: Long? = null,
    val exerciseName: String = "",
    val types: List<GoalType> = emptyList(),
    val type: GoalType? = null,
    val target: Double? = null,
    val targetSeconds: Long? = null,
    val weightUnit: UnitSystem = UnitSystem.METRIC,
    val distanceUnit: DistanceUnit = DistanceUnit.KILOMETRES,
    val weightIncrement: Double = 1.0,
    val start: LocalDate? = null,
    val end: LocalDate? = null,
    val targetError: GoalError? = null,
    val datesError: GoalError? = null,
    val refused: Boolean = false,
) {
    /** The exercise is known and records nothing a goal can measure (weight only). */
    val noGoalPossible: Boolean get() = exerciseId != null && exerciseName.isNotEmpty() && types.isEmpty()

    val measure: GoalMeasure? get() = type?.measure

    val canSave: Boolean get() = exerciseId != null && type != null

    /** A time goal's target is entered as hours, minutes and seconds. */
    val isTimeTarget: Boolean get() = measure == GoalMeasure.TIME
}
