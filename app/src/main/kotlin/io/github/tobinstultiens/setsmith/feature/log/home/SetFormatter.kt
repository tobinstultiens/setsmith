package io.github.tobinstultiens.setsmith.feature.log.home

import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.text.NumberFormat
import java.util.Locale

/** The short unit names used in a set summary, taken from string resources. */
data class UnitLabels(
    val kilograms: String,
    val pounds: String,
    val metres: String,
    val kilometres: String,
    val miles: String,
    val feet: String,
    val reps: String,
)

/**
 * Turns a logged set into the text shown in a row, for example `80 kg × 8` or `5 km · 25:00`.
 * Weights are shown in the [unitSystem]'s weight unit; distances in the unit they were entered in.
 */
class SetFormatter(
    private val unitSystem: UnitSystem,
    private val locale: Locale,
    private val labels: UnitLabels,
) {
    private val numberFormat =
        NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = 2
            isGroupingUsed = false
        }

    fun format(
        set: WorkoutSet,
        type: ExerciseType,
    ): String {
        val parts = mutableListOf<String>()
        if (type.hasWeight) parts += weight(set.weightKg)
        if (type.hasReps) parts += reps(set.reps, withLabel = !type.hasWeight && !type.hasDistance && !type.hasTime)
        if (type.hasDistance) parts += distance(set.distanceMetres, set.distanceUnit)
        if (type.hasTime) parts += time(set.durationSeconds)
        // Weight and reps, or weight and another value, read as "80 kg × 8"; a distance with a time as "5 km · 25:00".
        val separator = if (type.hasDistance && type.hasTime) " · " else " × "
        return parts.joinToString(separator)
    }

    private fun weight(kilograms: Double): String =
        when (unitSystem) {
            UnitSystem.METRIC -> "${numberFormat.format(kilograms)} ${labels.kilograms}"
            UnitSystem.IMPERIAL -> "${numberFormat.format(UnitConverter.kilogramsToPounds(kilograms))} ${labels.pounds}"
        }

    private fun reps(
        reps: Int,
        withLabel: Boolean,
    ): String = if (withLabel) "$reps ${labels.reps}" else reps.toString()

    private fun distance(
        metres: Double,
        unit: DistanceUnit,
    ): String {
        val label =
            when (unit) {
                DistanceUnit.METRES -> labels.metres
                DistanceUnit.KILOMETRES -> labels.kilometres
                DistanceUnit.MILES -> labels.miles
                DistanceUnit.FEET -> labels.feet
            }
        return "${numberFormat.format(UnitConverter.metresTo(metres, unit))} $label"
    }

    private fun time(seconds: Long): String {
        val hours = seconds / SECONDS_PER_HOUR
        val minutes = seconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
        val secs = seconds % SECONDS_PER_MINUTE
        return when {
            hours > 0 -> "%d:%02d:%02d".format(locale, hours, minutes, secs)
            else -> "%d:%02d".format(locale, minutes, secs)
        }
    }

    private companion object {
        const val SECONDS_PER_MINUTE = 60
        const val SECONDS_PER_HOUR = 3600
    }
}
