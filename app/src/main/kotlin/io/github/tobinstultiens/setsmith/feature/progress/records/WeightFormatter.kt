package io.github.tobinstultiens.setsmith.feature.progress.records

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLocale
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.shared.UnitLabels
import io.github.tobinstultiens.setsmith.shared.unitLabels
import java.text.NumberFormat
import java.util.Locale

/** Formats a weight in kilograms in the weight unit of [unitSystem], at most two decimals: `73.26 kg`. */
internal class WeightFormatter(
    private val unitSystem: UnitSystem,
    locale: Locale,
    private val labels: UnitLabels,
) {
    private val numberFormat =
        NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = UnitConverter.DISPLAY_DECIMALS
            isGroupingUsed = false
        }

    fun format(kilograms: Double): String {
        val label = if (unitSystem == UnitSystem.METRIC) labels.kilograms else labels.pounds
        return "${numberFormat.format(UnitConverter.toDisplayWeight(kilograms, unitSystem))} $label"
    }
}

@Composable
internal fun rememberWeightFormatter(unitSystem: UnitSystem): WeightFormatter {
    val locale = LocalLocale.current.platformLocale
    val labels = unitLabels()
    return remember(unitSystem, locale, labels) { WeightFormatter(unitSystem, locale, labels) }
}
