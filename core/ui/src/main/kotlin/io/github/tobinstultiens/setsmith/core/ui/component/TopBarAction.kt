package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * One action of a top bar; [description] is its name for TalkBack. It is an icon button, tinted with [tint] when that
 * is set (a state such as "has notes"). With [text] it shows that text in the same slot instead of the icon (the time
 * left of the rest timer, in tabular digits), at least 48 dp wide and high, and the slot is as wide as the text needs.
 */
data class TopBarAction(
    val icon: ImageVector,
    val description: String,
    val text: String? = null,
    val tint: Color = Color.Unspecified,
    val onClick: () -> Unit,
)

/** Most icon actions a [OneLineTopBar] shows, not counting its overflow. */
const val TOP_BAR_MAX_ACTIONS = 3
