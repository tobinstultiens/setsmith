package io.github.tobinstultiens.setsmith.shared

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.core.ui.theme.disabledButtonContainerColor
import io.github.tobinstultiens.setsmith.core.ui.theme.disabledButtonContentColor

/**
 * The confirming action of a tick list screen ("Copy 3 sets", "Share"): one full-width filled button at the bottom,
 * the same on every screen that uses [WorkoutTickList]. While it is not [enabled] it is dimmed and does nothing, and
 * [disabledReason], when set, is what TalkBack reads as its state ("Nothing is ticked").
 */
@Composable
fun TickListBottomBar(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disabledReason: String? = null,
) {
    Surface(modifier = modifier, tonalElevation = Spacing.Xs) {
        Button(
            onClick = onClick,
            enabled = enabled,
            colors =
                ButtonDefaults.buttonColors(
                    disabledContainerColor = disabledButtonContainerColor,
                    disabledContentColor = disabledButtonContentColor,
                ),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(Spacing.Lg)
                    .heightIn(min = Spacing.MinTouchTarget)
                    .semantics { if (!enabled && disabledReason != null) stateDescription = disabledReason },
        ) {
            Text(text)
        }
    }
}
