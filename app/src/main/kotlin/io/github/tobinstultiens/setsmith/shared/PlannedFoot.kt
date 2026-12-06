package io.github.tobinstultiens.setsmith.shared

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

/** [count] ("2 sets", "1/2") with [planned] planned sets named beside it ("2 sets, 1 planned"); as it is without. */
@Composable
fun withPlanned(
    count: String,
    planned: Int,
): String = if (planned > 0) stringResource(R.string.set_count_with_planned, count, planned) else count
