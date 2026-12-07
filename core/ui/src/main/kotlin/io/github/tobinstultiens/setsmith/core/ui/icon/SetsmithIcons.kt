package io.github.tobinstultiens.setsmith.core.ui.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/*
 * The few icons the app uses, as simple filled shapes on a 24 x 24 grid. Most are drawn for this app; the ones made
 * with `materialIcon` are paths of the Material icon set. They are all here so the app does not need the extended
 * Material icon library.
 */
private fun icon(
    name: String,
    pathBuilder: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
): ImageVector =
    ImageVector
        .Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .path(fill = SolidColor(Color.Black), pathBuilder = pathBuilder)
        .build()

/** An icon from the Material icon set, given as its SVG path data on the 24 x 24 grid (Apache License 2.0). */
private fun materialIcon(
    name: String,
    pathData: String,
): ImageVector =
    ImageVector
        .Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(pathData = PathParser().parsePathString(pathData).toNodes(), fill = SolidColor(Color.Black))
        .build()

object SetsmithIcons {
    /** Plus sign. */
    val Add: ImageVector =
        icon("Add") {
            moveTo(11f, 5f)
            horizontalLineTo(13f)
            verticalLineTo(11f)
            horizontalLineTo(19f)
            verticalLineTo(13f)
            horizontalLineTo(13f)
            verticalLineTo(19f)
            horizontalLineTo(11f)
            verticalLineTo(13f)
            horizontalLineTo(5f)
            verticalLineTo(11f)
            horizontalLineTo(11f)
            close()
        }

    /** Minus sign. */
    val Remove: ImageVector =
        icon("Remove") {
            moveTo(5f, 11f)
            horizontalLineTo(19f)
            verticalLineTo(13f)
            horizontalLineTo(5f)
            close()
        }

    /** Three dots, one above the other. */
    val MoreVert: ImageVector =
        icon("MoreVert") {
            for (cy in listOf(5f, 12f, 19f)) {
                moveTo(12f, cy - 2f)
                arcToRelative(2f, 2f, 0f, isMoreThanHalf = true, isPositiveArc = true, dx1 = 0f, dy1 = 4f)
                arcToRelative(2f, 2f, 0f, isMoreThanHalf = true, isPositiveArc = true, dx1 = 0f, dy1 = -4f)
                close()
            }
        }

    /** A calendar page: outline with a header bar. */
    val Calendar: ImageVector =
        icon("Calendar") {
            // Outer frame with the inner area cut out (even-odd fill is not needed: the inner path winds the other way).
            moveTo(5f, 4f)
            horizontalLineTo(19f)
            quadTo(20f, 4f, 20f, 5f)
            verticalLineTo(19f)
            quadTo(20f, 20f, 19f, 20f)
            horizontalLineTo(5f)
            quadTo(4f, 20f, 4f, 19f)
            verticalLineTo(5f)
            quadTo(4f, 4f, 5f, 4f)
            close()
            moveTo(6f, 10f)
            verticalLineTo(18f)
            horizontalLineTo(18f)
            verticalLineTo(10f)
            close()
        }

    /** A speech bubble, outline only: "no comment yet". */
    val Comment: ImageVector =
        icon("Comment") {
            // The bubble with its inner area cut out (the inner path winds the other way).
            moveTo(4f, 4f)
            horizontalLineTo(20f)
            verticalLineTo(16f)
            horizontalLineTo(8f)
            lineTo(4f, 20f)
            close()
            moveTo(6f, 6f)
            verticalLineTo(15.17f)
            lineTo(6.83f, 14f)
            horizontalLineTo(18f)
            verticalLineTo(6f)
            close()
        }

    /** A speech bubble with lines of text, filled: "this has a comment". */
    val CommentFilled: ImageVector =
        icon("CommentFilled") {
            moveTo(4f, 4f)
            horizontalLineTo(20f)
            verticalLineTo(16f)
            horizontalLineTo(8f)
            lineTo(4f, 20f)
            close()
            // Two lines of text cut out of the bubble.
            moveTo(7f, 7f)
            verticalLineTo(9f)
            horizontalLineTo(17f)
            verticalLineTo(7f)
            close()
            moveTo(7f, 11f)
            verticalLineTo(13f)
            horizontalLineTo(14f)
            verticalLineTo(11f)
            close()
        }

    /** A trophy cup with two handles: a personal record. */
    val Trophy: ImageVector =
        icon("Trophy") {
            // The bowl.
            moveTo(7f, 4f)
            horizontalLineTo(17f)
            verticalLineTo(9f)
            curveTo(17f, 11.76f, 14.76f, 14f, 12f, 14f)
            curveTo(9.24f, 14f, 7f, 11.76f, 7f, 9f)
            close()
            // The left handle, a ring open to the bowl, and the right one mirrored.
            moveTo(7f, 6f)
            horizontalLineTo(4f)
            verticalLineTo(9f)
            curveTo(4f, 10.5f, 5.2f, 11.5f, 7.2f, 11.8f)
            verticalLineTo(10.2f)
            curveTo(6.2f, 10f, 5.5f, 9.6f, 5.5f, 9f)
            verticalLineTo(7.5f)
            horizontalLineTo(7f)
            close()
            moveTo(17f, 6f)
            horizontalLineTo(20f)
            verticalLineTo(9f)
            curveTo(20f, 10.5f, 18.8f, 11.5f, 16.8f, 11.8f)
            verticalLineTo(10.2f)
            curveTo(17.8f, 10f, 18.5f, 9.6f, 18.5f, 9f)
            verticalLineTo(7.5f)
            horizontalLineTo(17f)
            close()
            // The stem and the base.
            moveTo(11f, 14f)
            horizontalLineTo(13f)
            verticalLineTo(17f)
            horizontalLineTo(11f)
            close()
            moveTo(8f, 18f)
            horizontalLineTo(16f)
            verticalLineTo(20f)
            horizontalLineTo(8f)
            close()
        }

    /** Chevron pointing left, for "previous". */
    val ChevronLeft: ImageVector =
        icon("ChevronLeft") {
            moveTo(15.41f, 7.41f)
            lineTo(14f, 6f)
            lineToRelative(-6f, 6f)
            lineToRelative(6f, 6f)
            lineToRelative(1.41f, -1.41f)
            lineTo(10.83f, 12f)
            close()
        }

    /** Chevron pointing right, for "next". */
    val ChevronRight: ImageVector =
        icon("ChevronRight") {
            moveTo(10f, 6f)
            lineTo(8.59f, 7.41f)
            lineTo(13.17f, 12f)
            lineToRelative(-4.58f, 4.59f)
            lineTo(10f, 18f)
            lineToRelative(6f, -6f)
            close()
        }

    /** Two horizontal bars, the handle a row is dragged by. */
    val DragHandle: ImageVector =
        icon("DragHandle") {
            for (top in listOf(9f, 13f)) {
                moveTo(4f, top)
                horizontalLineTo(20f)
                verticalLineTo(top + 2f)
                horizontalLineTo(4f)
                close()
            }
        }

    /** Arrow pointing left, for "back". */
    val ArrowBack: ImageVector =
        icon("ArrowBack") {
            moveTo(20f, 11f)
            horizontalLineTo(7.8f)
            lineToRelative(5.6f, -5.6f)
            lineTo(12f, 4f)
            lineToRelative(-8f, 8f)
            lineToRelative(8f, 8f)
            lineToRelative(1.4f, -1.4f)
            lineTo(7.8f, 13f)
            horizontalLineTo(20f)
            close()
        }

    /** A sheet of paper with lines of text, outline only: "no notes yet" (the notes action of the training screen). */
    val Notes: ImageVector =
        icon("Notes") {
            moveTo(5f, 3f)
            horizontalLineTo(19f)
            verticalLineTo(21f)
            horizontalLineTo(5f)
            close()
            // The inner area cut out (this path winds the other way).
            moveTo(7f, 5f)
            verticalLineTo(19f)
            horizontalLineTo(17f)
            verticalLineTo(5f)
            close()
            // Two thin lines of text on the sheet.
            for ((top, end) in listOf(9f to 15f, 13f to 13f)) {
                moveTo(9f, top)
                horizontalLineTo(end)
                verticalLineTo(top + 1.5f)
                horizontalLineTo(9f)
                close()
            }
        }

    /** A sheet of paper with lines of text, filled: "this exercise has notes or a link". */
    val NotesFilled: ImageVector =
        icon("NotesFilled") {
            moveTo(5f, 3f)
            horizontalLineTo(19f)
            verticalLineTo(21f)
            horizontalLineTo(5f)
            close()
            // Three lines of text cut out of the sheet.
            for ((top, end) in listOf(7f to 16f, 11f to 16f, 15f to 13f)) {
                moveTo(8f, top)
                verticalLineTo(top + 2f)
                horizontalLineTo(end)
                verticalLineTo(top)
                close()
            }
        }

    /** An hourglass with a bar at the top and the bottom: the rest timer action of the training screen (TLS-01). */
    val Hourglass: ImageVector =
        icon("Hourglass") {
            moveTo(5f, 2f)
            horizontalLineTo(19f)
            verticalLineTo(4f)
            horizontalLineTo(17.5f)
            lineTo(13f, 11.2f)
            verticalLineTo(12.8f)
            lineTo(17.5f, 20f)
            horizontalLineTo(19f)
            verticalLineTo(22f)
            horizontalLineTo(5f)
            verticalLineTo(20f)
            horizontalLineTo(6.5f)
            lineTo(11f, 12.8f)
            verticalLineTo(11.2f)
            lineTo(6.5f, 4f)
            horizontalLineTo(5f)
            close()
        }

    /** Three horizontal bars: the menu icon that opens the navigation drawer. */
    val Menu: ImageVector =
        materialIcon("Menu", "M3,18h18v-2L3,16v2zM3,13h18v-2L3,11v2zM3,6v2h18L21,6L3,6z")

    /** A bulleted list: show as a list. */
    val List: ImageVector =
        materialIcon(
            "List",
            "M4,10.5c-0.83,0 -1.5,0.67 -1.5,1.5s0.67,1.5 1.5,1.5 1.5,-0.67 1.5,-1.5 -0.67,-1.5 -1.5,-1.5zM4,4.5" +
                "c-0.83,0 -1.5,0.67 -1.5,1.5S3.17,7.5 4,7.5 5.5,6.83 5.5,6 4.83,4.5 4,4.5zM4,16.5c-0.83,0 -1.5,0.68 " +
                "-1.5,1.5s0.68,1.5 1.5,1.5 1.5,-0.68 1.5,-1.5 -0.67,-1.5 -1.5,-1.5zM7,19h14v-2L7,17v2zM7,13h14v-2L7," +
                "11v2zM7,5v2h14L21,5L7,5z",
        )

    /** Three bars getting shorter: filter. */
    val Filter: ImageVector =
        materialIcon("Filter", "M10,18h4v-2h-4v2zM3,6v2h18L21,6L3,6zM6,13h12v-2L6,11v2z")

    /** A funnel, filled: a filter is on (the plain [Filter] is the three bars). */
    val FilterOn: ImageVector =
        materialIcon(
            "FilterOn",
            "M4.25,5.61C6.27,8.2 10,13 10,13v6c0,0.55 0.45,1 1,1h2c0.55,0 1,-0.45 1,-1v-6c0,0 3.72,-4.8 5.74,-7.39 " +
                "0.51,-0.66 0.04,-1.61 -0.79,-1.61H5.04c-0.83,0 -1.3,0.95 -0.79,1.61z",
        )

    /** A calendar page with today's square marked: go to today. */
    val Today: ImageVector =
        materialIcon(
            "Today",
            "M19,3h-1L18,1h-2v2L8,3L8,1L6,1v2L5,3c-1.11,0 -1.99,0.9 -1.99,2L3,19c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 " +
                "2,-2L21,5c0,-1.1 -0.9,-2 -2,-2zM19,19L5,19L5,8h14v11zM7,10h5v5L7,15z",
        )

    /** A calendar page with a row of three days: a range of dates, as the date range of the records. */
    val DateRange: ImageVector =
        materialIcon(
            "DateRange",
            "M9,11H7v2h2v-2zM13,11h-2v2h2v-2zM17,11h-2v2h2v-2zM19,4h-1V2h-2v2H8V2H6v2H5c-1.11,0 -1.99,0.9 -1.99,2L3," +
                "20c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2zM19,20H5V9h14v11z",
        )

    /** Four squares: show as a grid, such as the calendar's month view. */
    val GridView: ImageVector =
        materialIcon(
            "GridView",
            "M3,3v8h8L11,3L3,3zM9,9L5,9L5,5h4v4zM3,13v8h8v-8L3,13zM9,19L5,19v-4h4v4zM13,3v8h8L21,3h-8zM19,9h-4L15,5" +
                "h4v4zM13,13v8h8v-8h-8zM19,19h-4v-4h4v4z",
        )

    /** Three sliders: display options. */
    val Tune: ImageVector =
        materialIcon(
            "Tune",
            "M3,17v2h6v-2L3,17zM3,5v2h10L13,5L3,5zM13,21v-2h8v-2h-8v-2h-2v6h2zM7,9v2L3,11v2h4v2h2L9,9L7,9zM21,13v-2" +
                "L11,11v2h10zM15,9h2L17,7h4L21,5h-4L17,3h-2v6z",
        )

    /** A pencil: edit. */
    val Edit: ImageVector =
        materialIcon(
            "Edit",
            "M3,17.25V21h3.75L17.81,9.94l-3.75,-3.75L3,17.25zM20.71,7.04c0.39,-0.39 0.39,-1.02 0,-1.41l-2.34,-2.34" +
                "c-0.39,-0.39 -1.02,-0.39 -1.41,0l-1.83,1.83 3.75,3.75 1.83,-1.83z",
        )

    /** Two overlapping sheets: copy. */
    val ContentCopy: ImageVector =
        materialIcon(
            "ContentCopy",
            "M16,1L4,1c-1.1,0 -2,0.9 -2,2v14h2L4,3h12L16,1zM19,5L8,5c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h11" +
                "c1.1,0 2,-0.9 2,-2L21,7c0,-1.1 -0.9,-2 -2,-2zM19,21L8,21L8,7h11v14z",
        )

    /** A small triangle pointing down: the caret of a title that opens a list. */
    val ArrowDropDown: ImageVector = materialIcon("ArrowDropDown", "M7,10l5,5 5,-5z")

    /** A check mark: the chosen segment of a segmented choice. */
    val Check: ImageVector = materialIcon("Check", "M9,16.17L4.83,12l-1.42,1.41L9,19 21,7l-1.41,-1.41z")

    /** A stopwatch: the rest timer. */
    val Timer: ImageVector =
        materialIcon(
            "Timer",
            "M15,1L9,1v2h6L15,1zM11,14h2L13,8h-2v6zM19.03,7.39l1.42,-1.42c-0.43,-0.51 -0.9,-0.99 -1.41,-1.41l-1.42," +
                "1.42C16.07,4.74 14.12,4 12,4c-4.97,0 -9,4.03 -9,9s4.02,9 9,9 9,-4.03 9,-9c0,-2.12 -0.74,-4.07 " +
                "-1.97,-5.61zM12,20c-3.87,0 -7,-3.13 -7,-7s3.13,-7 7,-7 7,3.13 7,7 -3.13,7 -7,7z",
        )

    /** Two linked chain links: a superset, the exercises done together. */
    val Link: ImageVector =
        materialIcon(
            "Link",
            "M3.9,12c0,-1.71 1.39,-3.1 3.1,-3.1h4L11,7L7,7c-2.76,0 -5,2.24 -5,5s2.24,5 5,5h4v-1.9L7,15.1" +
                "c-1.71,0 -3.1,-1.39 -3.1,-3.1zM8,13h8v-2L8,11v2zM17,7h-4v1.9h4c1.71,0 3.1,1.39 3.1,3.1s-1.39,3.1 " +
                "-3.1,3.1h-4L13,17h4c2.76,0 5,-2.24 5,-5s-2.24,-5 -5,-5z",
        )

    /** A house: the workout log (home) in the navigation drawer. */
    val Home: ImageVector = materialIcon("Home", "M10,20v-6h4v6h5v-8h3L12,3 2,12h3v8z")

    /** A barbell: the exercises in the navigation drawer. */
    val FitnessCenter: ImageVector =
        materialIcon(
            "FitnessCenter",
            "M20.57,14.86L22,13.43 20.57,12 17,15.57 8.43,7 12,3.43 10.57,2 9.14,3.43 7.71,2 5.57,4.14 4.14,2.71 " +
                "2.71,4.14l1.43,1.43L2,7.71l1.43,1.43L2,10.57 3.43,12 7,8.43 15.57,17 12,20.57 13.43,22l1.43,-1.43" +
                "L16.29,22l2.14,-2.14 1.43,1.43 1.43,-1.43 -1.43,-1.43L22,16.29z",
        )

    /** A head and shoulders: the body tracker in the navigation drawer. */
    val Person: ImageVector =
        materialIcon(
            "Person",
            "M12,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4 -4,1.79 -4,4 1.79,4 4,4zM12,14c-2.67,0 -8,1.34 -8,4v2h16v-2" +
                "c0,-2.66 -5.33,-4 -8,-4z",
        )

    /** Three bars of different heights: the analysis in the navigation drawer. */
    val BarChart: ImageVector =
        materialIcon("BarChart", "M5,9.2h3L8,19L5,19zM10.6,5h2.8v14h-2.8zM16.2,13L19,13v6h-2.8z")

    /** A flag on a pole: the goals in the navigation drawer. */
    val Flag: ImageVector = materialIcon("Flag", "M14.4,6L14,4H5v17h2v-7h5.6l0.4,2h7V6z")

    /** A pocket calculator: the plate calculator in the navigation drawer. */
    val Calculator: ImageVector =
        icon("Calculator") {
            // The body with its display and keys cut out (the inner paths wind the other way).
            moveTo(6f, 3f)
            horizontalLineTo(18f)
            quadTo(19f, 3f, 19f, 4f)
            verticalLineTo(20f)
            quadTo(19f, 21f, 18f, 21f)
            horizontalLineTo(6f)
            quadTo(5f, 21f, 5f, 20f)
            verticalLineTo(4f)
            quadTo(5f, 3f, 6f, 3f)
            close()
            moveTo(7f, 5f)
            verticalLineTo(9f)
            horizontalLineTo(17f)
            verticalLineTo(5f)
            close()
            for (cy in listOf(12f, 15f, 18f)) {
                for (cx in listOf(7f, 11f, 15f)) {
                    moveTo(cx, cy)
                    verticalLineTo(cy + 2f)
                    horizontalLineTo(cx + 2f)
                    verticalLineTo(cy)
                    close()
                }
            }
        }

    /** A tray with an arrow down into it: backup and export in the navigation drawer. */
    val Download: ImageVector =
        materialIcon("Download", "M5,20h14v-2H5V20zM19,9h-4V3H9v6H5l7,7L19,9z")

    /** A gear: settings in the navigation drawer. */
    val Settings: ImageVector =
        materialIcon(
            "Settings",
            "M19.14,12.94c0.04,-0.3 0.06,-0.61 0.06,-0.94c0,-0.32 -0.02,-0.64 -0.07,-0.94l2.03,-1.58c0." +
                "18,-0.14 0.23,-0.41 0.12,-0.61l-1.92,-3.32c-0.12,-0.22 -0.37,-0.29 -0.59,-0.22l-2.39,0.96c" +
                "-0.5,-0.38 -1.03,-0.7 -1.62,-0.94L14.4,2.81c-0.04,-0.24 -0.24,-0.41 -0.48,-0.41h-3.84c-0.2" +
                "4,0 -0.43,0.17 -0.47,0.41L9.25,5.35C8.66,5.59 8.12,5.92 7.63,6.29L5.24,5.33c-0.22,-0.08 -0" +
                ".47,0 -0.59,0.22L2.74,8.87C2.62,9.08 2.66,9.34 2.86,9.48l2.03,1.58C4.84,11.36 4.8,11.69 4." +
                "8,12s0.02,0.64 0.07,0.94l-2.03,1.58c-0.18,0.14 -0.23,0.41 -0.12,0.61l1.92,3.32c0.12,0.22 0" +
                ".37,0.29 0.59,0.22l2.39,-0.96c0.5,0.38 1.03,0.7 1.62,0.94l0.36,2.54c0.05,0.24 0.24,0.41 0." +
                "48,0.41h3.84c0.24,0 0.44,-0.17 0.47,-0.41l0.36,-2.54c0.59,-0.24 1.13,-0.56 1.62,-0.94l2.39" +
                ",0.96c0.22,0.08 0.47,0 0.59,-0.22l1.92,-3.32c0.12,-0.22 0.07,-0.47 -0.12,-0.61L19.14,12.94" +
                "zM12,15.6c-1.98,0 -3.6,-1.62 -3.6,-3.6s1.62,-3.6 3.6,-3.6s3.6,1.62 3.6,3.6S13.98,15.6 12,1" +
                "5.6z",
        )

    /** A filled five-pointed star: a favourite exercise. */
    val Star: ImageVector = icon("Star") { star(starPoints) }

    /** A five-pointed star, outline only: not a favourite. */
    val StarOutline: ImageVector =
        icon("StarOutline") {
            star(starPoints)
            // The same star, smaller and wound the other way, cut out of it.
            star(
                starPoints
                    .map { (x, y) -> scaled(x, STAR_CENTRE_X) to scaled(y, STAR_CENTRE_Y) }
                    .reversed(),
            )
        }
}

private const val STAR_CENTRE_X = 12f
private const val STAR_CENTRE_Y = 12.6f

/** The corners of the star, tips and the inner corners between them, clockwise from the bottom middle. */
private val starPoints =
    listOf(
        12f to 17.27f,
        18.18f to 21f,
        16.54f to 13.97f,
        22f to 9.24f,
        14.81f to 8.63f,
        12f to 2f,
        9.19f to 8.63f,
        2f to 9.24f,
        7.46f to 13.97f,
        5.82f to 21f,
    )

/** [value] moved towards [centre] to [STAR_HOLE] of its distance: the inner edge of the outline star. */
private fun scaled(
    value: Float,
    centre: Float,
): Float = centre + (value - centre) * STAR_HOLE

private const val STAR_HOLE = 0.55f

private fun androidx.compose.ui.graphics.vector.PathBuilder.star(points: List<Pair<Float, Float>>) {
    val (startX, startY) = points.first()
    moveTo(startX, startY)
    for ((x, y) in points.drop(1)) lineTo(x, y)
    close()
}
