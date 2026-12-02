package io.github.tobinstultiens.setsmith.core.ui.component

import io.github.tobinstultiens.setsmith.core.domain.calc.Stepping
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * The text and arithmetic rules of the number stepper, kept free of Compose so they are unit tested.
 *
 * Values are never negative and have at most [MAX_DECIMALS] decimals. Text shown to the user uses the
 * decimal separator of the given locale; typed text may use either "." or "," as the separator, because
 * keyboards differ in which one they offer.
 */
object NumberStepperLogic {
    const val MAX_DECIMALS = 2

    fun decimalSeparator(locale: Locale): Char = DecimalFormatSymbols.getInstance(locale).decimalSeparator

    /** Cleans up what the user typed: digits and at most one separator, written with the locale's separator. */
    fun sanitize(
        text: String,
        locale: Locale,
    ): String {
        val separator = decimalSeparator(locale)
        val result = StringBuilder()
        var hasSeparator = false
        var decimals = 0
        for (char in text) {
            when {
                char in '0'..'9' -> {
                    if (!hasSeparator) {
                        result.append(char)
                    } else if (decimals < MAX_DECIMALS) {
                        result.append(char)
                        decimals++
                    }
                }

                (char == '.' || char == ',' || char == separator) && !hasSeparator -> {
                    hasSeparator = true
                    result.append(separator)
                }
            }
        }
        return withoutLeadingZeros(result.toString(), separator)
    }

    /** "05" is "5" and "007.5" is "7.5", so typing into a field that shows 0 replaces the 0; "0.5" is kept. */
    private fun withoutLeadingZeros(
        text: String,
        separator: Char,
    ): String {
        val integerEnd = text.indexOf(separator).let { if (it < 0) text.length else it }
        val integerPart = text.substring(0, integerEnd).trimStart('0')
        val kept = if (integerPart.isEmpty() && integerEnd > 0) "0" else integerPart
        return kept + text.substring(integerEnd)
    }

    /** The number in [text] (typed or produced by [format]), or null when it is empty or not a number. */
    fun parse(
        text: String,
        locale: Locale,
    ): Double? {
        val cleaned = sanitize(text, locale)
        val normalised = cleaned.replace(decimalSeparator(locale), '.')
        if (normalised.isEmpty() || normalised == ".") return null
        return normalised.toBigDecimalOrNull()?.toDouble()
    }

    /** Formats [value] for display: no trailing zeros and the locale's decimal separator, "2,5" or "2.5". */
    fun format(
        value: Double,
        locale: Locale,
    ): String {
        val plain = BigDecimal.valueOf(value).setScale(MAX_DECIMALS, RoundingMode.HALF_UP).stripTrailingZeros()
        val text = if (plain.scale() < 0) plain.setScale(0).toPlainString() else plain.toPlainString()
        return text.replace('.', decimalSeparator(locale))
    }

    /** [current] plus [increment] ([increment] may be negative), but never below zero. */
    fun step(
        current: Double,
        increment: Double,
    ): Double = Stepping.step(current, increment)
}
