package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.annotation.StringRes
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules

/** The names TalkBack reads for the colours of [CategoryRules.palette], in palette order. */
internal val paletteColorNames: List<Int> =
    listOf(
        R.string.colour_red,
        R.string.colour_pink,
        R.string.colour_purple,
        R.string.colour_indigo,
        R.string.colour_blue,
        R.string.colour_cyan,
        R.string.colour_green,
        R.string.colour_olive,
        R.string.colour_amber,
        R.string.colour_orange,
        R.string.colour_deep_orange,
        R.string.colour_brown,
        R.string.colour_blue_grey,
    )

/** The name of [color]: its palette name, or "Current colour" for a colour from before the palette. */
@StringRes
internal fun colorName(color: Int): Int =
    paletteColorNames.getOrNull(CategoryRules.palette.indexOf(color)) ?: R.string.colour_current
