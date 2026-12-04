package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The bar at the top of the History tab while sets are selected for copying: a cancel button, how many are selected,
 * and "Copy" (enabled once a set is selected), which TalkBack reads as "Copy 2 sets to Dec 2, 2026" with the day they
 * are copied to ([copyDate]).
 */
@Composable
internal fun SelectionBar(
    count: Int,
    copyDate: LocalDate?,
    onCopyClick: () -> Unit,
    onCancelClick: () -> Unit,
) {
    val locale = LocalLocale.current.platformLocale
    val date = copyDate?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)).orEmpty()
    val copyDescription = pluralStringResource(R.plurals.history_copy_action, count, count, date)
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(end = Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onCancelClick) {
                Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.history_select_cancel))
            }
            Text(
                text = pluralStringResource(R.plurals.history_selection_count, count, count),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onCopyClick,
                enabled = count > 0,
                modifier =
                    Modifier
                        .heightIn(min = Spacing.MinTouchTarget)
                        .semantics { contentDescription = copyDescription },
            ) {
                Text(stringResource(R.string.history_copy))
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
