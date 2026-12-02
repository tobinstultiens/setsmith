package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.R
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * One logged set in a flat list: its number, the summary text ("82.5 kg x 8"), an optional comment and a
 * mark when it is a personal record. The caller formats [summary]; the row only lays it out.
 * The whole row is one tap target, at least 48 dp high, and is read out as a single item.
 */
@Composable
fun SetRow(
    number: Int,
    summary: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    comment: String? = null,
    isPersonalRecord: Boolean = false,
    isSelected: Boolean = false,
) {
    val recordDescription = stringResource(R.string.set_row_record)
    val description =
        buildString {
            append(number).append(", ").append(summary)
            if (comment != null) append(", ").append(comment)
            if (isPersonalRecord) append(", ").append(recordDescription)
        }
    val colors = MaterialTheme.colorScheme
    val rowColor = if (isSelected) colors.primaryContainer else colors.surface
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(rowColor)
                    .clickable(role = Role.Button, onClick = onClick)
                    .heightIn(min = Spacing.MinTouchTarget)
                    .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)
                    .semantics(mergeDescendants = true) {
                        contentDescription = description
                        selected = isSelected
                    },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.widthIn(min = Spacing.Xl),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = summary, style = MaterialTheme.typography.bodyLarge)
                if (comment != null) {
                    Text(
                        text = comment,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (isPersonalRecord) {
                Text(
                    text = stringResource(R.string.set_row_record_short),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@PreviewLightDark
@Composable
private fun SetRowPreview() {
    SetsmithTheme {
        Surface {
            Column {
                SetRow(number = 1, summary = "80 kg x 8", onClick = {})
                SetRow(
                    number = 2,
                    summary = "82.5 kg x 6",
                    onClick = {},
                    comment = "Felt heavy",
                    isPersonalRecord = true,
                )
                SetRow(number = 3, summary = "82.5 kg x 5", onClick = {}, isSelected = true)
            }
        }
    }
}
