package io.github.tobinstultiens.setsmith.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.format.RangeFormats
import io.github.tobinstultiens.setsmith.core.ui.format.SetColumnFormatter
import io.github.tobinstultiens.setsmith.core.ui.format.SetValueFormat

/**
 * The formatter of the set columns (the home screen's blocks, the Track tab), for the unit system the exercise's
 * weights are shown in and the locale of the screen.
 */
@Composable
fun rememberColumnFormatter(unitSystem: UnitSystem): SetColumnFormatter {
    val locale = LocalLocale.current.platformLocale
    val labels = unitLabels()
    val blank = stringResource(R.string.predefined_set_blank)
    val ranges = rangeFormats()
    return remember(unitSystem, locale, labels, blank, ranges) {
        SetColumnFormatter(SetValueFormat(unitSystem, locale, labels), blank, ranges)
    }
}

/** How a rep range is written and read (EFF-04): "8–12", "8 to 12". */
@Composable
fun rangeFormats(): RangeFormats =
    RangeFormats(
        shown = stringResource(R.string.rep_range_format),
        spoken = stringResource(R.string.rep_range_spoken_format),
    )
