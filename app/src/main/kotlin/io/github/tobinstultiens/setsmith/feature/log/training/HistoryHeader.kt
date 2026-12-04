package io.github.tobinstultiens.setsmith.feature.log.training

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.TotalsFigure
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTotals
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The weekday and date of a day in the locale's order: "Friday, December 4" in [currentYear], with the year
 * ("Saturday, November 28, 2025") in any other.
 */
internal fun dayTitle(
    date: LocalDate,
    locale: Locale,
    currentYear: Int,
): String {
    val pattern =
        if (date.year == currentYear) {
            DateFormat.getBestDateTimePattern(locale, "EEEEMMMMd")
        } else {
            DateFormat.getBestDateTimePattern(locale, "EEEEMMMMdy")
        }
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

/**
 * The one-line totals of a day at the end of its header: the set count and the headline figure of the exercise type
 * ([WorkoutTotals.headline]), "4 sets · 1,817.5 kg" for volume, "3 sets · 15 km" for a distance.
 */
@Composable
internal fun daySummary(
    totals: WorkoutTotals,
    formatter: HistoryFormatter,
): String {
    val sets = pluralStringResource(R.plurals.history_summary_sets, totals.setCount, totals.setCount)
    val figure =
        when (totals.headline) {
            TotalsFigure.VOLUME -> {
                totals.volumeKg?.let(formatter::weight)
            }

            TotalsFigure.WEIGHT -> {
                totals.weightKg?.let(formatter::weight)
            }

            TotalsFigure.REPS -> {
                totals.reps?.let { pluralStringResource(R.plurals.history_summary_reps, it, it) }
            }

            TotalsFigure.DURATION -> {
                totals.durationSeconds?.let(formatter::duration)
            }

            TotalsFigure.DISTANCE -> {
                totals.distanceMetres?.let { metres -> totals.distanceUnit?.let { formatter.distance(metres, it) } }
            }
        }
    return if (figure == null) sets else stringResource(R.string.history_summary, sets, figure)
}

/**
 * The header of a day: its weekday and full date at the start in the accent colour, its [summary] at the end in small
 * type, a rule under it. The whole header is one button of at least 48 dp that calls [onClick] (the totals dialog),
 * and TalkBack reads it as a heading with the totals.
 */
@Composable
internal fun DayHeader(
    title: String,
    summary: String,
    onClick: () -> Unit,
) {
    val label = stringResource(R.string.history_date_click_label)
    val description = stringResource(R.string.history_header_description, title, summary)
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.MinTouchTarget)
                    .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
                    .padding(top = Spacing.Sm, bottom = Spacing.Xs)
                    .semantics(mergeDescendants = true) {
                        heading()
                        contentDescription = description
                    },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f, fill = false).padding(end = Spacing.Sm),
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false,
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/**
 * All the totals of one day in a dialog, opened by its header. With [onGoToDayClick] (the exercise overview) a
 * "Go to day" button, named with the date for TalkBack, opens that day; Close and tapping outside call [onDismiss].
 */
@Composable
internal fun TotalsDialog(
    title: String,
    totals: WorkoutTotals,
    formatter: HistoryFormatter,
    onGoToDayClick: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TotalsLines(totals, formatter) },
        confirmButton = {
            if (onGoToDayClick != null) {
                val description = stringResource(R.string.history_go_to_day_description, title)
                TextButton(
                    onClick = onGoToDayClick,
                    modifier =
                        Modifier
                            .heightIn(min = Spacing.MinTouchTarget)
                            .semantics { contentDescription = description },
                ) {
                    Text(stringResource(R.string.history_go_to_day))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
                Text(stringResource(R.string.history_close))
            }
        },
    )
}
