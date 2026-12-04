package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.ui.graphics.vector.ImageVector

/** One icon button of a top bar; [description] is its name for TalkBack. */
data class TopBarAction(
    val icon: ImageVector,
    val description: String,
    val onClick: () -> Unit,
)

/** Most icon actions a [OneLineTopBar] shows, not counting its overflow. */
const val TOP_BAR_MAX_ACTIONS = 3
