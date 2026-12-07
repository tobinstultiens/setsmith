package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * A small dot in the colour of an exercise category. It is decoration next to the category name, so it
 * is hidden from TalkBack; colour is never the only carrier of the category.
 */
@Composable
fun CategoryMarker(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.size(12.dp).clip(CircleShape).background(color))
}
