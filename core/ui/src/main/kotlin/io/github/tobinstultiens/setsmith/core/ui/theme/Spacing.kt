package io.github.tobinstultiens.setsmith.core.ui.theme

import androidx.compose.ui.unit.dp

/** The spacing scale. Use these instead of ad-hoc dp values. */
object Spacing {
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 12.dp
    val Lg = 16.dp
    val Xl = 24.dp

    /** Smallest size of anything the user can tap. */
    val MinTouchTarget = 48.dp

    /** Height of a row that cannot be tapped on its own, such as a set inside an exercise block. */
    val DenseRow = 32.dp

    /** Corner radius of an exercise block. */
    val BlockCorner = 12.dp

    /** Height of a top bar. */
    val TopBarHeight = 56.dp
}
