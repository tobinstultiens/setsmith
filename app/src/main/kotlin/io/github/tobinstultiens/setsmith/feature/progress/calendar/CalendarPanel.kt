package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.component.dropTexts
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.SupersetHeader
import io.github.tobinstultiens.setsmith.shared.supersetBar
import io.github.tobinstultiens.setsmith.shared.supersetBarTag
import io.github.tobinstultiens.setsmith.shared.supersetMembership
import io.github.tobinstultiens.setsmith.shared.unitLabels
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The exercises with one line per set, formatted as the home screen does. The exercises of a superset (LOG-11) have
 * its name above the first one and a bar in its colour beside them, as on the home screen. The list view uses it for
 * its "show sets" option.
 */
@Composable
internal fun ExerciseSets(exercises: List<CalendarExerciseUi>) {
    val locale = LocalConfiguration.current.locales[0]
    val labels = unitLabels()
    val formatters =
        remember(locale, labels) {
            UnitSystem.entries.associateWith { SetFormatter(it, locale, labels) }
        }
    exercises.forEachIndexed { index, exercise ->
        val superset = exercise.superset
        if (superset != null && exercises.getOrNull(index - 1)?.superset?.id != superset.id) {
            SupersetHeader(superset)
        }
        val membership = supersetMembership(superset)
        SectionHeader(
            title = exercise.name,
            modifier =
                Modifier
                    .supersetBar(superset?.color)
                    .let { if (superset != null) it.testTag(supersetBarTag(exercise.exerciseId)) else it }
                    .semantics { if (membership != null) stateDescription = membership },
        )
        val formatter = formatters.getValue(exercise.weightUnit)
        for (numbered in exercise.sets) {
            val summary = formatter.format(numbered.set, exercise.type)
            // A drop sits under its set with an arrow instead of a number (EFF-03).
            val drop = dropTexts(numbered.number)
            val dropOf = drop.lead
            val lead = if (numbered.isDrop) drop.arrow else numbered.number.toString()
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .supersetBar(superset?.color)
                        .padding(horizontal = Spacing.Lg, vertical = Spacing.Xs)
                        .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
            ) {
                Text(
                    text = lead,
                    modifier =
                        Modifier.width(Spacing.Xl).semantics {
                            if (numbered.isDrop) contentDescription = dropOf
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column {
                    Text(text = summary, style = MaterialTheme.typography.bodyLarge)
                    if (numbered.set.comment.isNotEmpty()) {
                        Text(
                            text = numbered.set.comment,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** The short name of a weight unit, "kg" or "lb". */
@Composable
internal fun weightUnitLabel(system: UnitSystem): String =
    stringResource(if (system == UnitSystem.METRIC) R.string.unit_kilograms else R.string.unit_pounds)

/** A date in the long form of the device language. */
@Composable
internal fun longDate(date: LocalDate): String {
    val locale = LocalConfiguration.current.locales[0]
    return date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
}
