package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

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

@PreviewLightDark
@Composable
private fun CategoryMarkerPreview() {
    SetsmithTheme {
        Surface {
            Row {
                CategoryMarker(color = Color(0xFFD32F2F))
                Box(Modifier.width(Spacing.Sm).fillMaxHeight())
                CategoryMarker(color = Color(0xFF1976D2))
                Box(Modifier.width(Spacing.Sm).fillMaxHeight())
                Text("Chest", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
