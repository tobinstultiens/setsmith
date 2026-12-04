package io.github.tobinstultiens.setsmith.feature.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.domain.calc.DefaultPlates
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateCount
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

/** Height of the drawing of the bar. */
private val BarHeight = 96.dp

/** Thickness of the heaviest plate before the plates are squeezed to fit. */
private val PlateThickness = 16.dp

/** Space between two plates. */
private val PlateGap = 1.dp

/** Width of the line around each plate, so two plates of one colour stay apart. */
private val PlateOutline = 1.dp

/** Test tag of the drawing. */
internal const val PLATE_BAR_TAG = "plateBar"

/** One rectangle of the drawing, in pixels. */
internal data class BarRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

/** The rectangles of one side of the bar: the shaft, the collar and the plates from the inside out. */
internal data class BarGeometry(
    val shaft: BarRect,
    val collar: BarRect,
    val plates: List<BarRect>,
)

/**
 * The geometry of the drawn bar (TLS-03), apart from the drawing so it can be tested on the JVM. One side of the bar
 * is drawn, the sleeve to the right of the collar, with the plates from the inside out. A plate's height and thickness
 * grow with its weight against [heaviest] (the heaviest plate of the unit), from [MIN_FRACTION] of the full size for
 * the lightest; when the plates do not fit on the sleeve, they are all made thinner by the same factor.
 */
internal object PlateBarLayout {
    /** The size of the lightest plate, as a part of the size of the heaviest. */
    const val MIN_FRACTION = 0.35f

    /** Where the collar starts, as a part of the width. */
    private const val COLLAR_START = 0.14f

    /** Thickness of the collar and of the shaft, as parts of the width and of the height. */
    private const val COLLAR_WIDTH = 0.025f
    private const val COLLAR_HEIGHT = 0.3f
    private const val SHAFT_HEIGHT = 0.08f

    /** Free space after the last plate, as a part of the width. */
    private const val END_MARGIN = 0.03f

    /** How big a plate of [weight] is drawn, as a part of the heaviest plate. */
    fun fraction(
        weight: Double,
        heaviest: Double,
    ): Float {
        if (heaviest <= 0.0) return 1f
        val share = (weight / heaviest).coerceIn(0.0, 1.0).toFloat()
        return MIN_FRACTION + (1f - MIN_FRACTION) * share
    }

    /** The geometry for [weights] (one entry per plate, inside out) in a [width] by [height] area. */
    @Suppress("LongParameterList") // Sizes in pixels, which the caller takes from the density.
    fun layout(
        weights: List<Double>,
        heaviest: Double,
        width: Float,
        height: Float,
        thickness: Float,
        gap: Float,
    ): BarGeometry {
        val centre = height / 2f
        val shaftHeight = height * SHAFT_HEIGHT
        val collarHeight = height * COLLAR_HEIGHT
        val collar = BarRect(width * COLLAR_START, centre - collarHeight / 2f, width * COLLAR_WIDTH, collarHeight)
        val start = collar.left + collar.width + gap
        val room = (width * (1f - END_MARGIN) - start).coerceAtLeast(0f)
        val thicknesses = weights.map { thickness * fraction(it, heaviest) }
        val needed = thicknesses.sum() + gap * weights.size
        val squeeze = if (needed > room && needed > 0f) room / needed else 1f
        var left = start
        val plates =
            weights.mapIndexed { index, weight ->
                val plateHeight = height * fraction(weight, heaviest)
                val plate = BarRect(left, centre - plateHeight / 2f, thicknesses[index] * squeeze, plateHeight)
                left += plate.width + gap * squeeze
                plate
            }
        return BarGeometry(BarRect(0f, centre - shaftHeight / 2f, width, shaftHeight), collar, plates)
    }
}

/**
 * One side of a loaded bar (TLS-03): the shaft, the collar and [plates] from the inside out, each in its colour and
 * sized by its weight against [heaviest]. TalkBack reads [description], which lists the plates, so the colours are
 * never the only carrier; the drawing itself is one image.
 */
@Composable
internal fun PlateBar(
    plates: List<PlateCount>,
    heaviest: Double,
    description: String,
    modifier: Modifier = Modifier,
) {
    val weights = plates.flatMap { plate -> List(plate.count) { plate.weight } }
    val colors = plates.flatMap { plate -> List(plate.count) { Color(plate.color) } }
    val barColor = MaterialTheme.colorScheme.outline
    val edgeColor = MaterialTheme.colorScheme.onSurface
    Canvas(
        modifier =
            modifier
                .fillMaxWidth()
                .height(BarHeight)
                .testTag(PLATE_BAR_TAG)
                .semantics { contentDescription = description },
    ) {
        val geometry =
            PlateBarLayout.layout(
                weights = weights,
                heaviest = heaviest,
                width = size.width,
                height = size.height,
                thickness = PlateThickness.toPx(),
                gap = PlateGap.toPx(),
            )
        drawBar(geometry, colors, barColor, edgeColor)
    }
}

private fun DrawScope.drawBar(
    geometry: BarGeometry,
    colors: List<Color>,
    barColor: Color,
    edgeColor: Color,
) {
    val corner = CornerRadius(2.dp.toPx())
    geometry.shaft.let { drawRect(barColor, Offset(it.left, it.top), Size(it.width, it.height)) }
    geometry.collar.let { drawRoundRect(barColor, Offset(it.left, it.top), Size(it.width, it.height), corner) }
    geometry.plates.forEachIndexed { index, plate ->
        val topLeft = Offset(plate.left, plate.top)
        val size = Size(plate.width, plate.height)
        drawRoundRect(colors[index], topLeft, size, corner)
        drawRoundRect(edgeColor.copy(alpha = EDGE_ALPHA), topLeft, size, corner, style = Stroke(PlateOutline.toPx()))
    }
}

/** How strongly the line around a plate shows. */
private const val EDGE_ALPHA = 0.4f

@PreviewLightDark
@Composable
private fun PlateBarPreview() {
    val kilograms = DefaultPlates.kilograms
    SetsmithTheme {
        Surface {
            PlateBar(
                plates =
                    listOf(
                        PlateCount(25.0, 2, kilograms[1].color),
                        PlateCount(10.0, 1, kilograms[4].color),
                        PlateCount(2.5, 1, kilograms[6].color),
                        PlateCount(1.25, 1, kilograms[7].color),
                    ),
                heaviest = 50.0,
                description = "",
            )
        }
    }
}
