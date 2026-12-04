package io.github.tobinstultiens.setsmith.feature.progress.goals

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalMeasure
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalRules
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalUnits
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalValues
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.GoalRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.feature.progress.goals.GoalsViewModel.Companion.KEY_DISTANCE_UNIT
import io.github.tobinstultiens.setsmith.feature.progress.goals.GoalsViewModel.Companion.KEY_END
import io.github.tobinstultiens.setsmith.feature.progress.goals.GoalsViewModel.Companion.KEY_EXERCISE
import io.github.tobinstultiens.setsmith.feature.progress.goals.GoalsViewModel.Companion.KEY_FORM
import io.github.tobinstultiens.setsmith.feature.progress.goals.GoalsViewModel.Companion.KEY_REFUSED
import io.github.tobinstultiens.setsmith.feature.progress.goals.GoalsViewModel.Companion.KEY_START
import io.github.tobinstultiens.setsmith.feature.progress.goals.GoalsViewModel.Companion.KEY_TARGET
import io.github.tobinstultiens.setsmith.feature.progress.goals.GoalsViewModel.Companion.KEY_TRIED
import io.github.tobinstultiens.setsmith.feature.progress.goals.GoalsViewModel.Companion.KEY_TYPE
import io.github.tobinstultiens.setsmith.feature.progress.goals.GoalsViewModel.Companion.NEW_GOAL
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** What the goals screen is computed from: the stored goals, their exercises' sets and the settings involved. */
internal data class GoalData(
    val goals: List<Goal>,
    val sets: List<WorkoutSet>,
    val exercises: Map<Long, Exercise>,
    val appSystem: UnitSystem,
    val repCap: Int,
    val metricIncrement: Double,
    val imperialIncrement: Double,
)

/** The open form as kept in the saved state; [id] is [NEW_GOAL] for a goal that is not stored yet. */
internal data class GoalFormFields(
    val id: Long,
    val exerciseId: Long?,
    val type: GoalType?,
    val target: Double?,
    val start: LocalDate?,
    val end: LocalDate?,
    val distanceUnit: DistanceUnit?,
    val tried: Boolean,
    val refused: Boolean,
)

/**
 * Puts the goals screen's state together from [GoalData] and the form's fields. Every value comes from the domain:
 * current values from [GoalValues], units from [GoalUnits] and [WeightUnitRules], progress, state and validation from
 * [GoalRules]; this object only picks the inputs for each goal.
 */
internal object GoalsState {
    fun goalData(
        goals: GoalRepository,
        exercises: ExerciseRepository,
        settings: SettingsRepository,
    ): Flow<GoalData> =
        combine(
            combine(goals.observeGoals(), goals.observeGoalSets(), exercises.observeExercises(), ::Triple),
            settings.unitSystem,
            settings.recordRepCap,
            settings.weightIncrement(UnitSystem.METRIC),
            settings.weightIncrement(UnitSystem.IMPERIAL),
        ) { (stored, sets, all), appSystem, repCap, metric, imperial ->
            GoalData(stored, sets, all.associateBy { it.id }, appSystem, repCap, metric, imperial)
        }

    fun formFields(savedState: SavedStateHandle): Flow<GoalFormFields?> =
        combine(
            combine(
                savedState.getStateFlow<Long?>(KEY_FORM, null),
                savedState.getStateFlow<Long?>(KEY_EXERCISE, null),
                savedState.getStateFlow<String?>(KEY_TYPE, null),
                savedState.getStateFlow<Double?>(KEY_TARGET, null),
                ::FormHead,
            ),
            savedState.getStateFlow<String?>(KEY_START, null),
            savedState.getStateFlow<String?>(KEY_END, null),
            savedState.getStateFlow<String?>(KEY_DISTANCE_UNIT, null),
            combine(
                savedState.getStateFlow(KEY_TRIED, false),
                savedState.getStateFlow(KEY_REFUSED, false),
                ::Pair,
            ),
        ) { head, start, end, unit, (tried, refused) ->
            head.id?.let { id ->
                GoalFormFields(
                    id = id,
                    exerciseId = head.exerciseId,
                    type = GoalType.entries.firstOrNull { it.name == head.type },
                    target = head.target,
                    start = parseDate(start),
                    end = parseDate(end),
                    distanceUnit = DistanceUnit.entries.firstOrNull { it.name == unit },
                    tried = tried,
                    refused = refused,
                )
            }
        }

    /** Every goal whose exercise is known, in the stored order, with its current value and progress on [today]. */
    fun rows(
        data: GoalData,
        today: LocalDate,
    ): List<GoalRow> {
        val setsByExercise = data.sets.groupBy { it.exerciseId }
        return data.goals.mapNotNull { goal ->
            val exercise = data.exercises[goal.exerciseId] ?: return@mapNotNull null
            val sets = setsByExercise[goal.exerciseId].orEmpty()
            val weightUnit = WeightUnitRules.resolve(exercise.weightUnit, data.appSystem)
            val distanceUnit = GoalUnits.distanceUnit(sets, data.appSystem)
            val current = GoalValues.current(goal, exercise.type, sets, data.repCap)
            val shownCurrent = current?.let { GoalUnits.toShown(it.value, goal.type.measure, weightUnit, distanceUnit) }
            val shownTarget = GoalUnits.toShown(goal.target, goal.type.measure, weightUnit, distanceUnit)
            GoalRow(
                id = goal.id,
                exerciseName = exercise.name,
                exerciseType = exercise.type,
                type = goal.type,
                start = goal.start,
                end = goal.end,
                weightUnit = weightUnit,
                distanceUnit = distanceUnit,
                current = current,
                progress = GoalRules.progress(shownCurrent, shownTarget, goal.start, goal.end, today),
            )
        }
    }

    /** The form as shown: the exercise's name, types and units, the target in its shown unit, and the errors. */
    fun form(
        fields: GoalFormFields,
        data: GoalData,
    ): GoalFormState {
        val exercise = fields.exerciseId?.let { data.exercises[it] }
        val weightUnit = WeightUnitRules.resolve(exercise?.weightUnit ?: ExerciseWeightUnit.APP_DEFAULT, data.appSystem)
        val distanceUnit = fields.distanceUnit ?: DistanceUnit.defaultFor(data.appSystem)
        val measure = fields.type?.measure
        val shownTarget =
            if (measure == null || measure == GoalMeasure.TIME) {
                null
            } else {
                fields.target?.let { GoalUnits.toShown(it, measure, weightUnit, distanceUnit) }
            }
        return GoalFormState(
            isNew = fields.id == NEW_GOAL,
            exerciseId = fields.exerciseId,
            exerciseName = exercise?.name.orEmpty(),
            types = exercise?.let { GoalType.forType(it.type) }.orEmpty(),
            type = fields.type,
            target = shownTarget,
            targetSeconds = fields.target?.takeIf { measure == GoalMeasure.TIME }?.toLong(),
            weightUnit = weightUnit,
            distanceUnit = distanceUnit,
            weightIncrement = if (weightUnit == UnitSystem.METRIC) data.metricIncrement else data.imperialIncrement,
            start = fields.start,
            end = fields.end,
            targetError = GoalRules.targetError(fields.target).takeIf { fields.tried },
            datesError = GoalRules.datesError(fields.start, fields.end),
            refused = fields.refused,
        )
    }

    /** [text] as an ISO date, or null when it is empty or not one. */
    fun parseDate(text: String?): LocalDate? =
        try {
            text?.let(LocalDate::parse)
        } catch (_: DateTimeParseException) {
            null
        }

    private data class FormHead(
        val id: Long?,
        val exerciseId: Long?,
        val type: String?,
        val target: Double?,
    )
}
