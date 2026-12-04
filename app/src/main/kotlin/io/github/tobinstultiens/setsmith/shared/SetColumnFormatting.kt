package io.github.tobinstultiens.setsmith.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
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
    return remember(unitSystem, locale, labels, blank) {
        SetColumnFormatter(SetValueFormat(unitSystem, locale, labels), blank)
    }
}
