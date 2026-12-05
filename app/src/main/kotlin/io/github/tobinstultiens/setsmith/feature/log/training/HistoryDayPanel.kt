package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTotals
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * The totals of one day under its header, in the same panel as the details of a set: the date as the title, all the
 * totals, then the day's actions, each an icon with its label and at least 48 dp high: "View workout" ([onViewClick]),
 * "Edit sets" ([onEditClick]) and "Copy sets" ([onCopyClick]), and Close. An action whose callback is null is left out
 * (the read-only exercise overview only views the workout).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TotalsPanel(
    title: String,
    totals: WorkoutTotals,
    formatter: HistoryFormatter,
    onViewClick: (() -> Unit)?,
    onEditClick: (() -> Unit)?,
    onCopyClick: (() -> Unit)?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Panel(modifier) {
        Text(text = title, style = MaterialTheme.typography.titleSmall)
        TotalsLines(totals, formatter)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
            onViewClick?.let {
                DayAction(
                    SetsmithIcons.Today,
                    R.string.history_view_workout,
                    R.string.history_view_workout_description,
                    title,
                    it,
                )
            }
            onEditClick?.let {
                DayAction(
                    SetsmithIcons.Edit,
                    R.string.history_edit_sets,
                    R.string.history_edit_sets_description,
                    title,
                    it,
                )
            }
            onCopyClick?.let {
                DayAction(
                    SetsmithIcons.ContentCopy,
                    R.string.history_copy_sets,
                    R.string.history_copy_sets_description,
                    title,
                    it,
                )
            }
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
                Text(stringResource(R.string.history_close))
            }
        }
    }
}

@Composable
private fun DayAction(
    icon: ImageVector,
    label: Int,
    description: Int,
    title: String,
    onClick: () -> Unit,
) {
    val text = stringResource(description, title)
    TextButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = Spacing.MinTouchTarget).semantics { contentDescription = text },
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(stringResource(label), modifier = Modifier.padding(start = Spacing.Xs))
    }
}
