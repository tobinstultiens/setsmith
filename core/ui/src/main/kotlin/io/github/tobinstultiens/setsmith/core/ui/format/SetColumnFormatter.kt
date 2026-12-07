package io.github.tobinstultiens.setsmith.core.ui.format

import io.github.tobinstultiens.setsmith.core.domain.calc.SetColumnValue
import io.github.tobinstultiens.setsmith.core.domain.calc.SetColumns

/** One value of a set row: its [number] and, in small type after it, its [unit] (empty for a time). */
data class SetColumnText(
    val number: String,
    val unit: String = "",
    val spokenNumber: String = number,
) {
    /** The value as one phrase, as TalkBack reads it: "82.5 kg", "8 reps", "25:00", "8 to 12 reps". */
    val spoken: String get() = if (unit.isEmpty()) spokenNumber else "$spokenNumber $unit"
}

/**
 * How a rep range (EFF-04) is written in a column, [shown] ("%1$d–%2$d") and [spoken] ("%1$d to %2$d"), both with
 * the fewest and the most reps as arguments; from string resources.
 */
data class RangeFormats(
    val shown: String,
    val spoken: String,
)

/** The texts of the two value columns of a set row; [first] is null where the exercise type has one value. */
data class SetColumnTexts(
    val first: SetColumnText?,
    val second: SetColumnText,
)

/**
 * Turns the [SetColumns] of a set (which value goes in which column is decided in `:core:domain`) into the texts of
 * the columns, with units and the locale's number format, from the same pieces as the running text of
 * `SetFormatter` ([SetValueFormat]). A blank value of a routine's predefined set is shown as [blank] (a dash, from a string resource).
 * A planned set's rep range is written with [ranges] ("8–12", read "8 to 12").
 */
class SetColumnFormatter(
    private val format: SetValueFormat,
    private val blank: String,
    private val ranges: RangeFormats,
) {
    fun format(columns: SetColumns): SetColumnTexts = SetColumnTexts(columns.first?.let(::text), text(columns.second))

    private fun text(value: SetColumnValue): SetColumnText =
        when (value) {
            is SetColumnValue.Weight -> {
                SetColumnText(format.weightNumber(value.kilograms), format.weightUnit)
            }

            is SetColumnValue.Reps -> {
                SetColumnText(value.count.toString(), format.repsUnit(value.count))
            }

            is SetColumnValue.RepRange -> {
                SetColumnText(
                    number = ranges.shown.format(value.min, value.max),
                    unit = format.repsUnit,
                    spokenNumber = ranges.spoken.format(value.min, value.max),
                )
            }

            is SetColumnValue.Distance -> {
                SetColumnText(format.distanceNumber(value.metres, value.unit), format.distanceUnit(value.unit))
            }

            is SetColumnValue.Time -> {
                SetColumnText(format.time(value.seconds))
            }

            is SetColumnValue.Blank -> {
                SetColumnText(blank)
            }
        }
}
