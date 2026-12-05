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

/** The ticked and total sets of an exercise in the dense style of the log ("2/3"); TalkBack reads "2 of 3 sets done". */
@Composable
fun ProgressCount(
    progress: CompletionProgress,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.progress_count_description, progress.completed, progress.total)
    Text(
        text = stringResource(R.string.progress_count, progress.completed, progress.total),
        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = TABULAR_FIGURES),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.semantics { contentDescription = description },
    )
}

/** The OpenType feature that gives digits equal widths, so counts under each other line up. */
private const val TABULAR_FIGURES = "tnum"

/**
 * A [SetCount] as an exercise list shows it, right-aligned by its caller: "2/3" ([ProgressCount]) while sets are
 * ticked off, else "3 sets" ("1 set", "0 sets"), in the same type and tabular figures.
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
                text = pluralStringResource(R.plurals.set_count, count.sets, count.sets),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = TABULAR_FIGURES),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = modifier,
            )
        }
    }
}
