package io.github.tobinstultiens.setsmith.shared

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * The foot of a list with planned rows (EFF-06, mock-up `docs/design/effort-drop-sets/Main.dc.html`): once, under the
 * list, what the grey rows are and when they count. The Track tab and the home screen show it while a row is planned.
 */
@Composable
fun PlannedFoot(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.planned_sets_foot),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = Spacing.Lg, end = Spacing.Lg, top = Spacing.Sm),
    )
}

/**
 * A count of [done] sets with [planned] planned ones (EFF-06), by one rule wherever sets are counted: [doneText]
 * ("2 sets", "1/2", "Copy 2 sets") with the planned ones beside it ("2 sets, 1 planned"); while none is done only the
 * planned ones, in the string [plannedOnly] with their number ("3 planned", "Copy 3 planned"); without planned sets
 * [doneText] as it is.
 */
@Composable
fun withPlanned(
    done: Int,
    doneText: String,
    planned: Int,
    @StringRes plannedOnly: Int,
): String =
    when {
        planned == 0 -> doneText
        done == 0 -> stringResource(plannedOnly, planned)
        else -> stringResource(R.string.set_count_with_planned, doneText, planned)
    }
