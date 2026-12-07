package io.github.tobinstultiens.setsmith.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.PlanSummary
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem

/**
 * A routine set's plan as one row shows it (EFF-04, mock-up `docs/design/effort-drop-sets/Plan.dc.html`): the
 * [text] ("– kg × 8–12 reps"), the effort target at the row's end ([mark], "@8", read as [markSpoken], "target
 * effort 8") and the drops on a second line ([detail], "then drop to 70%, 50%"); null where the set plans none.
 */
data class PlanLine(
    val text: String,
    val mark: String? = null,
    val markSpoken: String? = null,
    val detail: String? = null,
)

/** The texts a [PlanSummaryFormatter] takes from string resources. */
data class PlanTexts(
    val blank: String,
    val range: String,
    val effort: String,
    val effortSpoken: String,
    val drops: String,
    val dropPercent: String,
    val dropSeparator: String,
)

/**
 * Turns a [PlanSummary] into a [PlanLine]: the one place the plan list and the routine's day view build their lines
 * from (EFF-04); the "Log all" review shows the values in the set columns and takes only the drops' line and the
 * spoken target from here. A blank field is a dash; a weight keeps its unit ("– kg") and the reps are named
 * ("8–12 reps"), as on the board; a distance and a time are shown as [SetFormatter] shows them.
 */
class PlanSummaryFormatter(
    private val sets: SetFormatter,
    private val texts: PlanTexts,
) {
    fun format(
        summary: PlanSummary,
        type: ExerciseType,
    ): PlanLine {
        val separator = if (type.hasDistance && type.hasTime) " · " else " × "
        val effort = summary.effort?.value
        return PlanLine(
            text = valueParts(summary, type).joinToString(separator),
            mark = effort?.let { texts.effort.format(it) },
            markSpoken = effort?.let { texts.effortSpoken.format(it) },
            detail =
                summary.drops.takeIf { it.isNotEmpty() }?.let { drops ->
                    texts.drops.format(drops.joinToString(texts.dropSeparator) { texts.dropPercent.format(it) })
                },
        )
    }

    /** The values of [type] in order, a blank one as a dash, the reps as the range when there is one. */
    private fun valueParts(
        summary: PlanSummary,
        type: ExerciseType,
    ): List<String> {
        val values = summary.values
        val parts = mutableListOf<String>()
        if (type.hasWeight) parts += (values.weightKg?.let(sets::weight) ?: "${texts.blank} ${sets.weightUnit}")
        if (type.hasReps) parts += "${repsText(summary)} ${sets.repsUnit(singleReps(summary) ?: 2)}"
        if (type.hasDistance) {
            parts += values.distanceMetres?.let { sets.distanceText(it, values.distanceUnit ?: DistanceUnit.METRES) }
                ?: texts.blank
        }
        if (type.hasTime) parts += values.durationSeconds?.let(sets::timeText) ?: texts.blank
        return parts
    }

    /** The rep count when the plan names one number (no range), for the unit's plural. */
    private fun singleReps(summary: PlanSummary): Int? = summary.values.reps.takeIf { summary.range == null }

    private fun repsText(summary: PlanSummary): String {
        val range = summary.range
        return when {
            range != null -> texts.range.format(range.min, range.max)
            summary.values.reps != null -> summary.values.reps.toString()
            else -> texts.blank
        }
    }
}

/** The [PlanTexts] of the app's string resources. */
@Composable
fun planTexts(): PlanTexts =
    PlanTexts(
        blank = stringResource(R.string.predefined_set_blank),
        range = stringResource(R.string.rep_range_format),
        effort = stringResource(R.string.plan_summary_effort),
        effortSpoken = stringResource(R.string.plan_summary_effort_spoken),
        drops = stringResource(R.string.plan_summary_drops),
        dropPercent = stringResource(R.string.plan_drop_percent),
        dropSeparator = stringResource(R.string.plan_summary_drop_separator),
    )

/** A [PlanSummaryFormatter] for weights in [units], kept while they, the locale and the texts stay. */
@Composable
fun rememberPlanSummaryFormatter(units: UnitSystem): PlanSummaryFormatter {
    val locale = LocalLocale.current.platformLocale
    val labels = unitLabels()
    val texts = planTexts()
    return remember(units, locale, labels, texts) { PlanSummaryFormatter(SetFormatter(units, locale, labels), texts) }
}
