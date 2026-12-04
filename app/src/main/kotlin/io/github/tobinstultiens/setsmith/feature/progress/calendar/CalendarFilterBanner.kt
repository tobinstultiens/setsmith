package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryMatch
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** Shows that a filter limits the calendar, what it is, and clears it in one tap. */
@Composable
internal fun FilterBanner(
    filter: CalendarFilterUi,
    onClear: () -> Unit,
) {
    val summary = filterSummary(filter)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics { stateDescription = summary }
                .padding(start = Spacing.Lg, end = Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(vertical = Spacing.Xs)) {
            Text(
                text = stringResource(R.string.calendar_filter_active),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(text = summary, style = MaterialTheme.typography.bodySmall)
        }
        TextButton(onClick = onClear, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
            Text(stringResource(R.string.calendar_filter_clear))
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun filterSummary(filter: CalendarFilterUi): String {
    val parts = mutableListOf<String>()
    if (filter.selectedCategoryNames.isNotEmpty()) {
        val names = filter.selectedCategoryNames.joinToString(", ")
        parts +=
            stringResource(
                if (filter.categoryMatch == CategoryMatch.ALL) {
                    R.string.calendar_filter_summary_categories_all
                } else {
                    R.string.calendar_filter_summary_categories_any
                },
                names,
            )
    }
    filter.selectedExercise?.let { exercise ->
        val criteria = mutableListOf(exercise.name)
        if (filter.showWeight && filter.weightText.isNotBlank()) {
            criteria +=
                stringResource(
                    R.string.calendar_filter_summary_criterion_weight,
                    filter.weightText,
                    weightUnitLabel(filter.weightUnit),
                )
        }
        if (filter.showReps && filter.repsText.isNotBlank()) {
            criteria += stringResource(R.string.calendar_filter_summary_criterion_reps, filter.repsText)
        }
        parts += criteria.joinToString(", ")
    }
    return parts.joinToString(" + ")
}
