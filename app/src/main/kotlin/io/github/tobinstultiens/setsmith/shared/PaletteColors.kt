package io.github.tobinstultiens.setsmith.shared

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

// The colours of the category palette, for categories (EXR-02) and supersets (LOG-11).

/** Diameter of a colour swatch; its touch target is [Spacing.MinTouchTarget]. */
private val SwatchSize = 36.dp

/** Width of the ring around the chosen swatch. */
private val SelectedRingWidth = 3.dp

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

/** The palette [colors] as swatches to choose one from, [selected] ringed; TalkBack reads each colour's name. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorChoices(
    colors: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    FlowRow(modifier = Modifier.fillMaxWidth().selectableGroup()) {
        for (color in colors) {
            val isSelected = color == selected
            val name = stringResource(colorName(color))
            Box(
                modifier =
                    Modifier
                        .size(Spacing.MinTouchTarget)
                        .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(color) }
                        .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(SwatchSize)
                            .clip(CircleShape)
                            .background(Color(color))
                            .then(
                                if (isSelected) {
                                    Modifier.border(
                                        BorderStroke(SelectedRingWidth, MaterialTheme.colorScheme.onSurface),
                                        CircleShape,
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                )
            }
        }
    }
}
