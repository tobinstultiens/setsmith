package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * One action of a top bar; [description] is its name for TalkBack. It is an icon button, tinted with [tint] when that
 * is set (a state such as "has notes"). With [text] it shows that text in the same slot instead of the icon (the time
 * left of the rest timer, in tabular digits), at least 48 dp wide and high, and the slot is as wide as the text needs.
 * While it is not [enabled] it is dimmed and does nothing (Save of a form that cannot be saved yet). A
 * [stateDescription] ("On", "Off") is what TalkBack reads after the name for an action that is switched, such as the
 * favourite star of the exercise editor.
 */
data class TopBarAction(
    val icon: ImageVector,
    val description: String,
    val text: String? = null,
    val tint: Color = Color.Unspecified,
    val enabled: Boolean = true,
    val stateDescription: String? = null,
    val onClick: () -> Unit,
)

/** Most icon actions a [OneLineTopBar] shows, not counting its overflow. */
const val TOP_BAR_MAX_ACTIONS = 3
