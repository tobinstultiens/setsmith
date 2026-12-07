package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.ui.R

/** The effort of a set row (EFF-02) as it is drawn ([mark], "@8") and as TalkBack reads it ([spoken], "effort 8"). */
internal class EffortTexts(
    val mark: String,
    val spoken: String,
)

/** The texts of [effort] in a row of a list with [widths], or null when the set has none or the list no effort column. */
@Composable
internal fun effortTexts(
    effort: Effort?,
    widths: SetColumnWidths,
): EffortTexts? =
    effort?.takeIf { widths.effort.value > 0f }?.let {
        EffortTexts(
            mark = stringResource(R.string.set_row_effort_mark, it.value),
            spoken = stringResource(R.string.set_row_effort, it.value),
        )
    }

/**
 * The effort marker "@8" (or what stands in its column: "drop", a planned drop's "50%") in [effortMarkStyle], in the
 * accent colour. The value line places it at the end of its column and gives it the font size of the units, which
 * grows only up to 1.3 times. Empty for a set without effort.
 */
@Composable
internal fun EffortMark(
    mark: String?,
    modifier: Modifier = Modifier,
) {
    Text(
        text = mark.orEmpty(),
        style = effortMarkStyle(MaterialTheme.typography),
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.End,
        maxLines = 1,
        softWrap = false,
        modifier = modifier,
    )
}

/** The type of the effort marker: small and with tabular figures. */
internal fun effortMarkStyle(typography: Typography): TextStyle =
    typography.labelMedium.copy(fontFeatureSettings = "tnum")
