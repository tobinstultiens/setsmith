package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.time.LocalDate

/**
 * "What you log" of the exercise editor (UI-14): an [ExerciseType] seen as one or two measures, the four [SetField]s
 * (weight, reps, distance, time) that are switched on. The ten types are exactly the ten ways to pick one or two of
 * the four, so [typeOf] and [measuresOf] are each other's inverse and no other type can be reached.
 *
 * A choice is a list in the order the measures were chosen, the earliest first; [toggle] needs that order to know which
 * of two measures a third one replaces.
 */
object ExerciseMeasures {
    /** The most measures an exercise records. */
    const val MAX = 2

    /** The measures of [type] in the type's own order: weight, reps, distance, time. */
    fun measuresOf(type: ExerciseType): List<SetField> =
        buildList {
            if (type.hasWeight) add(SetField.WEIGHT)
            if (type.hasReps) add(SetField.REPS)
            if (type.hasDistance) add(SetField.DISTANCE)
            if (type.hasTime) add(SetField.TIME)
        }

    /** The type that records exactly [measures] (one or two, in any order). */
    fun typeOf(measures: Collection<SetField>): ExerciseType {
        val set = measures.toSet()
        require(set.size in 1..MAX) { "An exercise records one or two measures, not ${set.size}" }
        return ExerciseType.entries.first { measuresOf(it).toSet() == set }
    }

    /**
     * [chosen] after the user taps [tapped]. A measure that is off is turned on; with two already on, it replaces the
     * one chosen earlier. A measure that is on is turned off, unless it is the only one: one is always on.
     */
    fun toggle(
        chosen: List<SetField>,
        tapped: SetField,
    ): List<SetField> =
        when {
            tapped in chosen -> if (chosen.size == 1) chosen else chosen - tapped
            chosen.size < MAX -> chosen + tapped
            else -> chosen.drop(1) + tapped
        }

    /**
     * The order of choice to use for [type] given the order the user [chosen] them in: that order when it holds
     * exactly the type's measures, else (a type that was loaded, or set some other way) the type's own order.
     */
    fun orderFor(
        type: ExerciseType,
        chosen: List<SetField>?,
    ): List<SetField> {
        val own = measuresOf(type)
        return if (chosen != null && chosen.size == own.size && chosen.toSet() == own.toSet()) chosen else own
    }

    /**
     * The example set the editor shows under the toggles, for weights shown in [unit]: 60 kg (or 135 lb), 8 reps,
     * 5 km, 25:00. The editor writes it with the app's set formatting, so it reads like a logged set.
     */
    fun sampleSet(unit: UnitSystem): WorkoutSet =
        WorkoutSet(
            exerciseId = 0,
            date = SAMPLE_DATE,
            weightKg = UnitConverter.toStoredKilograms(if (unit == UnitSystem.METRIC) SAMPLE_KG else SAMPLE_LB, unit),
            reps = SAMPLE_REPS,
            distanceMetres = UnitConverter.toMetres(SAMPLE_KILOMETRES, DistanceUnit.KILOMETRES),
            distanceUnit = DistanceUnit.KILOMETRES,
            durationSeconds = SAMPLE_SECONDS,
        )

    private val SAMPLE_DATE: LocalDate = LocalDate.of(2026, 1, 1)
    private const val SAMPLE_KG = 60.0
    private const val SAMPLE_LB = 135.0
    private const val SAMPLE_REPS = 8
    private const val SAMPLE_KILOMETRES = 5.0
    private const val SAMPLE_SECONDS = 25L * 60
}
