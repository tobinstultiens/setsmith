package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.ui.R

/**
 * What stands at the start of a row ([start]: the number or a drop's arrow), at its end ([mark]: "@8", "drop", or a
 * planned drop's "50%") with how that is read ([spoken]), and what TalkBack reads first ([lead]: "3, planned").
 */
internal class RowMarks(
    val start: String?,
    val mark: String?,
    val spoken: String?,
    val lead: String?,
)

@Composable
internal fun rowMarks(
    number: Int?,
    effort: Effort?,
    isDrop: Boolean,
    isPlanned: Boolean,
    dropPercent: Int?,
    widths: SetColumnWidths,
): RowMarks {
    val effortTexts = effortTexts(effort.takeUnless { isDrop }, widths)
    val drop = if (isDrop) dropTexts(number) else null
    val planned = stringResource(R.string.set_row_planned).takeIf { isPlanned }
    val percent =
        dropPercent?.takeIf { isDrop && isPlanned }?.let { stringResource(R.string.set_row_drop_percent, it) }
    return RowMarks(
        start = drop?.arrow ?: number?.toString(),
        mark = percent ?: drop?.mark ?: effortTexts?.mark,
        spoken = percent ?: effortTexts?.spoken,
        lead = listOfNotNull(drop?.lead ?: number?.toString(), planned).joinToString(", ").ifEmpty { null },
    )
}
