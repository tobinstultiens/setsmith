package io.github.tobinstultiens.setsmith.shared

import android.content.res.Resources
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.calc.SharedVolume
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutShare
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** The words of a shared workout, read from string resources ([workoutShareLabels]). */
class WorkoutShareLabels(
    val units: UnitLabels,
    val setCount: (Int) -> String,
    val volume: (String) -> String,
    val daySetCount: (String) -> String,
    val dayVolume: (String) -> String,
    val effort: (Int) -> String,
    val drop: (String) -> String,
)

/** The words of a shared workout in the language of [resources]. */
fun workoutShareLabels(resources: Resources): WorkoutShareLabels =
    WorkoutShareLabels(
        units = unitLabels(resources),
        setCount = { count -> resources.getQuantityString(R.plurals.share_set_count, count, count) },
        volume = { amount -> resources.getString(R.string.share_volume, amount) },
        daySetCount = { sets -> resources.getString(R.string.share_day_set_count, sets) },
        dayVolume = { amount -> resources.getString(R.string.share_day_volume, amount) },
        effort = { value -> resources.getString(R.string.share_effort, value) },
        drop = { set -> resources.getString(R.string.share_drop, set) },
    )

/**
 * The plain text of "Share workout" (LOG-08): the one place that lays out what [WorkoutShare] contains. No app name,
 * no advertising line, no emoji. For example, with both options on:
 *
 * ```
 * Wednesday, December 2, 2026
 * Short on time
 *
 * Bench Press
 * 1. 80 kg × 8 @8
 *    Paused
 * 2. 82.5 kg × 6
 *    ↳ drop 40 kg × 12
 * 2 sets
 * Volume: 1135 kg
 *
 * Total: 2 sets
 * Total volume: 1135 kg
 * ```
 *
 * The date is written out in full; the workout comment follows it, as on the home screen. Each exercise follows
 * after an empty line with its sets numbered in the day's order, in the units the screens show them in
 * ([SetFormatter]: weights in the exercise's unit, distances in the unit they were entered in, two decimals at most),
 * each followed by its effort as " @8" when it has one (EFF-02; [WorkoutShare] holds none while "Track effort" is
 * off); a set comment follows its set, indented, one line per line of the comment. A drop (EFF-03) has no number of
 * its own: it follows its set on its own line, indented and marked "↳ drop", so plain text shows it belongs to the set
 * above; its comment is indented once more. The set count and volume of an exercise
 * and the day's totals are there only when the options add them.
 */
class WorkoutShareText(
    private val labels: WorkoutShareLabels,
    private val locale: Locale,
) {
    private val numbers =
        NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = 2
            isGroupingUsed = false
        }

    /**
     * The lines of one set: "2. 60 kg × 8 @9", or for a drop "   ↳ drop 42.5 kg × 10", then its comment indented
     * under it, once more for a drop. [values] is the set's values as text.
     */
    private fun setLines(
        numbered: NumberedSet,
        values: String,
    ): List<String> {
        val set = numbered.set
        val line =
            if (numbered.isDrop) {
                "$INDENT${labels.drop(values)}"
            } else {
                "${numbered.number}. $values${set.effort?.let { " ${labels.effort(it.value)}" }.orEmpty()}"
            }
        val commentIndent = if (numbered.isDrop) INDENT + INDENT else INDENT
        val comment = if (set.comment.isBlank()) emptyList() else set.comment.lines().map { "$commentIndent$it" }
        return listOf(line) + comment
    }

    fun format(share: WorkoutShare): String {
        val lines = mutableListOf<String>()
        lines += share.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
        share.workoutComment?.let { lines += it.lines() }
        for (exercise in share.exercises) {
            val sets = SetFormatter(exercise.weightUnits, locale, labels.units)
            lines += ""
            lines += exercise.name
            for (numbered in exercise.sets) lines += setLines(numbered, sets.format(numbered.set, exercise.type))
            exercise.setCount?.let { lines += labels.setCount(it) }
            exercise.volume?.let { lines += labels.volume(weight(it)) }
        }
        share.totals?.let { totals ->
            lines += ""
            totals.setCount?.let { lines += labels.daySetCount(labels.setCount(it)) }
            totals.volume?.let { lines += labels.dayVolume(weight(it)) }
        }
        return lines.joinToString("\n")
    }

    private fun weight(volume: SharedVolume): String {
        val unit = if (volume.units == UnitSystem.METRIC) labels.units.kilograms else labels.units.pounds
        return "${numbers.format(volume.amount)} $unit"
    }

    private companion object {
        const val INDENT = "   "
    }
}
