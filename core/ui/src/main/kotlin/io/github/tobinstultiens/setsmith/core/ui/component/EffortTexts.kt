package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.ui.R
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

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
 * The effort marker "@8" in its column, [width] wide at least so the rows of a list line up, right-aligned. Small type
 * in the accent colour that grows with the font size only up to [maxFontScale], as the units do. Empty for a set
 * without effort.
 */
@Composable
internal fun EffortMark(
    mark: String?,
    width: TextUnit,
    maxFontScale: Float,
) {
    val density = LocalDensity.current
    val markDensity = Density(density.density, density.fontScale.coerceAtMost(maxFontScale))
    CompositionLocalProvider(LocalDensity provides markDensity) {
        Text(
            text = mark.orEmpty(),
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
            // 4 dp after the reps' unit: with the comment, record and checkbox controls a row of 1000 kg and 100
            // reps still fits 360 dp at font scale 1.
            modifier =
                Modifier
                    .padding(start = Spacing.Xs)
                    .widthIn(min = with(markDensity) { width.toDp() }),
        )
    }
}
