package io.github.tobinstultiens.setsmith.core.domain.export

import io.github.tobinstultiens.setsmith.core.domain.calc.DistanceConversion
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementConversion
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.Measurement
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem

/** The columns of the workout file and the cells of one set. */
object WorkoutLayout {
    val header: List<String> =
        listOf(
            "Date",
            "Exercise",
            "Category",
            "Weight",
            "Weight Unit",
            "Reps",
            "Distance",
            "Distance Unit",
            "Time",
            "Set Type",
            "Comment",
            "Effort",
            "Drop Of Set",
        )

    /**
     * The unit system an exercise's weights are written in: the one its screens show them in, its own weight unit
     * resolved against the app's ([WeightUnitRules.resolve]).
     */
    private fun weightSystemOf(
        exercise: Exercise,
        appSystem: UnitSystem,
    ): UnitSystem = WeightUnitRules.resolve(exercise.weightUnit, appSystem)

    /**
     * The cells of [set] of [exercise] in the category named [categoryName]. Which values are filled is decided by
     * the exercise's type, not by the stored value: a value the type does not record is an empty cell, a recorded
     * zero is `0`. Weights are shown in [system], rounded as the screens round them; a distance is in the unit it
     * was entered in. The two columns of EFF-01 come last, so a reader of the older columns is not affected: the
     * set's effort (6 to 10, empty without one) and, for a drop, [dropOfSet], the number of the set it follows among
     * the exercise's sets that day as sets are numbered (`DropChains.numbered`; empty for every other set).
     */
    fun row(
        set: WorkoutSet,
        exercise: Exercise,
        categoryName: String,
        system: UnitSystem,
        dropOfSet: Int? = null,
    ): List<String> {
        val type = exercise.type
        val decimals = UnitConverter.DISPLAY_DECIMALS
        val weightSystem = weightSystemOf(exercise, system)
        return listOf(
            ExportFormats.date(set.date),
            Csv.text(exercise.name),
            Csv.text(categoryName),
            if (type.hasWeight) {
                ExportFormats.number(
                    UnitConverter.toDisplayWeight(set.weightKg, weightSystem),
                    decimals,
                )
            } else {
                ""
            },
            if (type.hasWeight) ExportFormats.weightUnit(weightSystem) else "",
            if (type.hasReps) set.reps.toString() else "",
            if (type.hasDistance) {
                ExportFormats.number(DistanceConversion.toDisplay(set.distanceMetres, set.distanceUnit), decimals)
            } else {
                ""
            },
            if (type.hasDistance) ExportFormats.distanceUnit(set.distanceUnit) else "",
            if (type.hasTime) ExportFormats.duration(set.durationSeconds) else "",
            ExportFormats.setType(set.setType),
            Csv.text(set.comment),
            set.effort
                ?.value
                ?.toString()
                .orEmpty(),
            dropOfSet?.toString().orEmpty(),
        )
    }
}

/** The columns of the body tracker file and the cells of one entry. */
object BodyLayout {
    val header: List<String> = listOf("Date", "Time", "Measurement", "Value", "Unit", "Comment")

    /** The cells of [entry] of [measurement], the value in the unit the body tracker shows it in for [system]. */
    fun row(
        entry: MeasurementEntry,
        measurement: Measurement,
        system: UnitSystem,
    ): List<String> {
        val shown = MeasurementConversion.shownUnit(measurement.unit, system)
        val value = MeasurementConversion.toShown(entry.value, measurement.unit, system)
        return listOf(
            ExportFormats.date(entry.dateTime.toLocalDate()),
            ExportFormats.clock(entry.dateTime.toLocalTime()),
            Csv.text(measurement.name),
            ExportFormats.number(value, MeasurementConversion.SHOWN_DECIMALS),
            Csv.text(ExportFormats.measurementUnit(shown, measurement.customUnit)),
            Csv.text(entry.comment),
        )
    }
}
