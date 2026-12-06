package io.github.tobinstultiens.setsmith.shared

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCount

/**
 * The ticked and total sets of an exercise in the dense style of the log ("2/3"); TalkBack reads "2 of 3 sets done".
 * Planned sets (EFF-06) are named beside it: "1/2, 1 planned".
 */
@Composable
fun ProgressCount(
    progress: CompletionProgress,
    modifier: Modifier = Modifier,
) {
    val count = SetCount.CompletedOfTotal(progress)
    val description = setCountDescription(count)
    Text(
        text = setCountText(count),
        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = TABULAR_FIGURES),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.semantics { contentDescription = description },
    )
}

/** The OpenType feature that gives digits equal widths, so counts under each other line up. */
private const val TABULAR_FIGURES = "tnum"

/**
 * A [SetCount] as an exercise list shows it, right-aligned by its caller: "2/3" ([ProgressCount]) while sets are
 * ticked off, else "3 sets" ("1 set", "0 sets"), in the same type and tabular figures; planned sets (EFF-06) are named
 * beside done ones, "2 sets, 1 planned".
 */
@Composable
fun SetCountText(
    count: SetCount,
    modifier: Modifier = Modifier,
) {
    when (count) {
        is SetCount.CompletedOfTotal -> {
            ProgressCount(count.progress, modifier)
        }

        is SetCount.Total -> {
            Text(
                text = setCountText(count),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = TABULAR_FIGURES),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = modifier,
            )
        }
    }
}

/**
 * The words of [count]: "2/3", "3 sets", with planned sets beside them ("2 sets, 1 planned", "1/2, 1 planned"); while
 * none is done yet only the planned ones ("3 planned", not "0 sets, 3 planned" or "0/0, 3 planned").
 */
@Composable
fun setCountText(count: SetCount): String {
    plannedOnly(count)?.let { return it }
    val done =
        when (count) {
            is SetCount.CompletedOfTotal -> {
                stringResource(R.string.progress_count, count.progress.completed, count.progress.total)
            }

            is SetCount.Total -> {
                pluralStringResource(R.plurals.set_count, count.sets, count.sets)
            }
        }
    return withPlanned(done, count.planned)
}

/** What TalkBack reads for [count]: "2 of 3 sets done", "3 sets", with the planned ones beside them. */
@Composable
fun setCountDescription(count: SetCount): String =
    plannedOnly(count) ?: when (count) {
        is SetCount.CompletedOfTotal -> {
            withPlanned(
                stringResource(R.string.progress_count_description, count.progress.completed, count.progress.total),
                count.planned,
            )
        }

        is SetCount.Total -> {
            setCountText(count)
        }
    }

/** "3 planned" while [count] has planned sets and no done one (EFF-06), else null. */
@Composable
private fun plannedOnly(count: SetCount): String? {
    val done =
        when (count) {
            is SetCount.CompletedOfTotal -> count.progress.total
            is SetCount.Total -> count.sets
        }
    return if (done == 0 && count.planned > 0) stringResource(R.string.set_count_planned_only, count.planned) else null
}
