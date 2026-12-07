package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * A small action at the end of a [LargeNumberStepper]'s label line (EFF-05, board
 * `docs/design/effort-drop-sets/Main.dc.html`): [text] ("Try 62.5 kg") in `labelMedium` and the accent colour on a
 * fully rounded `primaryContainer` pill. TalkBack reads it as a button named [description] instead of [text]. Its
 * touch target is 48 dp high and at least 48 dp wide, laid over the line rather than in it, so the line keeps its
 * height with and without the chip.
 */
data class LabelChip(
    val text: String,
    val description: String,
    val onClick: () -> Unit,
)

/**
 * The pill of a [LabelChip]. Its tap target is 48 dp high whatever height the line gives it (`requiredHeightIn`), so
 * the target reaches over the line's padding while the line keeps its own height.
 */
@Composable
internal fun LabelChipView(chip: LabelChip) {
    Box(
        modifier =
            Modifier
                .requiredHeightIn(min = Spacing.MinTouchTarget)
                .widthIn(min = Spacing.MinTouchTarget)
                .clickable(role = Role.Button, onClick = chip.onClick)
                .clearAndSetSemantics {
                    contentDescription = chip.description
                    role = Role.Button
                    onClick {
                        chip.onClick()
                        true
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = chip.text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            modifier =
                Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = CHIP_PADDING_HORIZONTAL, vertical = CHIP_PADDING_VERTICAL),
        )
    }
}

// Its 16 sp line and 2 dp above and below stay within the label's 20 sp line.
private val CHIP_PADDING_HORIZONTAL = 10.dp
private val CHIP_PADDING_VERTICAL = 2.dp

@PreviewLightDark
@Composable
private fun LabelChipPreview() {
    SetsmithTheme {
        Surface {
            LargeNumberStepper(
                value = 60.0,
                onValueChange = {},
                increment = 2.5,
                label = "Weight (kg)",
                chip = LabelChip("Try 62.5 kg", "Suggested weight 62.5 kg", {}),
            )
        }
    }
}
