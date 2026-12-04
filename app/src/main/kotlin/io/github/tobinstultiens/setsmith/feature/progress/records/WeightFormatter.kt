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

    /** The unit's label, `kg` or `lb`. */
    val unit: String get() = if (unitSystem == UnitSystem.METRIC) labels.kilograms else labels.pounds

    /** The number of [format] without the unit: `73.26`. */
    fun number(kilograms: Double): String = numberFormat.format(UnitConverter.toDisplayWeight(kilograms, unitSystem))

    fun format(kilograms: Double): String = "${number(kilograms)} $unit"
}

@Composable
internal fun rememberWeightFormatter(unitSystem: UnitSystem): WeightFormatter {
    val locale = LocalLocale.current.platformLocale
    val labels = unitLabels()
    return remember(unitSystem, locale, labels) { WeightFormatter(unitSystem, locale, labels) }
}
