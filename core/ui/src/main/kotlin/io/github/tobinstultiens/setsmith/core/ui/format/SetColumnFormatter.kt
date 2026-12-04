package io.github.tobinstultiens.setsmith.core.ui.format

import io.github.tobinstultiens.setsmith.core.domain.calc.SetColumnValue
import io.github.tobinstultiens.setsmith.core.domain.calc.SetColumns

/** One value of a set row: its [number] and, in small type after it, its [unit] (empty for a time). */
data class SetColumnText(
    val number: String,
    val unit: String = "",
) {
    /** The value as one phrase, as TalkBack reads it: "82.5 kg", "8 reps", "25:00". */
    val spoken: String get() = if (unit.isEmpty()) number else "$number $unit"
}

/** The texts of the two value columns of a set row; [first] is null where the exercise type has one value. */
data class SetColumnTexts(
    val first: SetColumnText?,
    val second: SetColumnText,
)

/**
 * Turns the [SetColumns] of a set (which value goes in which column is decided in `:core:domain`) into the texts of
 * the columns, with units and the locale's number format, from the same pieces as the running text of
 * `SetFormatter` ([SetValueFormat]). A blank value of a routine's predefined set is shown as [blank] (a dash, from a string resource).
 */
class SetColumnFormatter(
    private val format: SetValueFormat,
    private val blank: String,
) {
    fun format(columns: SetColumns): SetColumnTexts = SetColumnTexts(columns.first?.let(::text), text(columns.second))

    private fun text(value: SetColumnValue): SetColumnText =
        when (value) {
            is SetColumnValue.Weight -> {
                SetColumnText(format.weightNumber(value.kilograms), format.weightUnit)
            }

            is SetColumnValue.Reps -> {
                SetColumnText(value.count.toString(), format.repsUnit)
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
