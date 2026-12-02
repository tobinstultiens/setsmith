package io.github.tobinstultiens.setsmith.core.domain.calc

import java.math.BigDecimal
import java.math.RoundingMode

/** This number rounded half up to [decimals] decimals, in decimal arithmetic. */
internal fun Double.roundedTo(decimals: Int): Double =
    BigDecimal.valueOf(this).setScale(decimals, RoundingMode.HALF_UP).toDouble()
