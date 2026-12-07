package io.github.tobinstultiens.setsmith.shared

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.format.SetValueFormat
import java.util.Locale

/** The short unit names used in a set summary, taken from string resources. */
typealias UnitLabels = io.github.tobinstultiens.setsmith.core.ui.format.UnitLabels

/**
 * Turns a logged set into the text shown in a row, for example `80 kg × 8` or `5 km · 25:00`.
 * Weights are shown in the [unitSystem]'s weight unit; distances in the unit they were entered in.
 */
class SetFormatter(
    unitSystem: UnitSystem,
    locale: Locale,
    labels: UnitLabels,
) {
    private val valueFormat = SetValueFormat(unitSystem, locale, labels)

    fun format(
        set: WorkoutSet,
        type: ExerciseType,
    ): String {
        val parts = mutableListOf<String>()
        if (type.hasWeight) parts += weight(set.weightKg)
        if (type.hasReps) parts += reps(set.reps, withLabel = !type.hasWeight && !type.hasDistance && !type.hasTime)
        if (type.hasDistance) parts += distance(set.distanceMetres, set.distanceUnit)
        if (type.hasTime) parts += time(set.durationSeconds)
        return parts.joinToString(separator(type))
    }

    /**
     * A predefined set of a routine (RTN-02) as text, as [format] shows a logged set; a blank field is shown as
     * [blank], for example `– × 8`.
     */
    fun format(
        values: PredefinedSetValues,
        type: ExerciseType,
        blank: String,
    ): String {
        val parts = mutableListOf<String>()
        if (type.hasWeight) parts += values.weightKg?.let(::weight) ?: blank
        if (type.hasReps) {
            parts += values.reps?.let { reps(it, withLabel = !type.hasWeight && !type.hasDistance && !type.hasTime) }
                ?: blank
        }
        if (type.hasDistance) {
            parts += values.distanceMetres?.let { distance(it, values.distanceUnit ?: DistanceUnit.METRES) } ?: blank
        }
        if (type.hasTime) parts += values.durationSeconds?.let(::time) ?: blank
        return parts.joinToString(separator(type))
    }

    // Weight and reps, or weight and another value, read as "80 kg × 8"; a distance with a time as "5 km · 25:00".
    private fun separator(type: ExerciseType) = if (type.hasDistance && type.hasTime) " · " else " × "

    /** The weight unit of the unit system: `kg`. */
    val weightUnit: String get() = valueFormat.weightUnit

    /** The reps unit: `reps`. */
    val repsUnit: String get() = valueFormat.repsUnit

    /** The unit of [count] reps: `rep` for one, `reps` otherwise. */
    fun repsUnit(count: Int): String = valueFormat.repsUnit(count)

    /** A distance of [metres] in [unit] with its unit: `5 km`. */
    fun distanceText(
        metres: Double,
        unit: DistanceUnit,
    ): String = distance(metres, unit)

    /** A time of [seconds]: `25:00`. */
    fun timeText(seconds: Long): String = time(seconds)

    /** A weight in kilograms in the weight unit of the unit system, with its unit: `82.5 kg`. */
    fun weight(kilograms: Double): String = "${valueFormat.weightNumber(kilograms)} ${valueFormat.weightUnit}"

    private fun reps(
        reps: Int,
        withLabel: Boolean,
    ): String = if (withLabel) "$reps ${valueFormat.repsUnit(reps)}" else reps.toString()

    private fun distance(
        metres: Double,
        unit: DistanceUnit,
    ): String = "${valueFormat.distanceNumber(metres, unit)} ${valueFormat.distanceUnit(unit)}"

    private fun time(seconds: Long): String = valueFormat.time(seconds)
}
