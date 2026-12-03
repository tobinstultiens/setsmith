package io.github.tobinstultiens.setsmith.core.ui.chart

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Renders a chart to a picture that can leave the app (PRG-03 sharing), with the same drawing as the screen. */
object LineChartImage {
    private const val WIDTH_DP = 360
    private const val HEIGHT_DP = 240
    private const val SCALE = 3f
    private const val CACHE_SIZE = 8
    private const val SUBTITLE_OFFSET_DP = 24
    private const val LABEL_SP = 11
    private const val TITLE_SP = 16
    private val Padding = 16.dp
    private val TitleColor = Color(0xFF1B1F1F)
    private val TitleHeight = 52.dp

    /**
     * The chart of [spec] on a plain white background under [title] and [subtitle], in the colours of the light theme,
     * [WIDTH_DP] by [HEIGHT_DP] dp at a scale of 3 pixels per dp. No selection is drawn.
     */
    fun render(
        context: Context,
        spec: LineChartSpec,
        title: String,
        subtitle: String,
    ): ImageBitmap {
        val density = Density(SCALE)
        val colors = LineChartColors.Light
        val width = (WIDTH_DP * SCALE).toInt()
        val height = (HEIGHT_DP * SCALE).toInt() + with(density) { TitleHeight.roundToPx() }
        val bitmap = ImageBitmap(width, height)
        val measurer = TextMeasurer(createFontFamilyResolver(context), density, LayoutDirection.Ltr, CACHE_SIZE)
        val label = TextStyle(color = colors.label, fontSize = LABEL_SP.sp)
        val padding = with(density) { Padding.toPx() }
        val titleHeight = with(density) { TitleHeight.toPx() }
        val chartWidth = width - 2 * padding
        val chartHeight = height - titleHeight - padding
        val layout = LineChartLayout.of(spec, chartWidth, chartHeight, ChartDimensions.margins(density))
        val size = Size(width.toFloat(), height.toFloat())
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(bitmap), size) {
            drawRect(colors.background)
            drawText(
                measurer,
                title,
                Offset(padding, padding / 2),
                TextStyle(color = TitleColor, fontSize = TITLE_SP.sp, fontWeight = FontWeight.Medium),
                maxLines = 1,
            )
            drawText(measurer, subtitle, Offset(padding, padding / 2 + SUBTITLE_OFFSET_DP * SCALE), label, maxLines = 1)
            drawContext.transform.translate(padding, titleHeight)
            drawLineChart(spec, layout, colors, measurer, label, selectedIndex = null)
        }
        return bitmap
    }
}
