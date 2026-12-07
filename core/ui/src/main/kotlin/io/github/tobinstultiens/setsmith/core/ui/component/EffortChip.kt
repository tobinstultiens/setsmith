package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * The effort of the set being entered, as a chip at the end of a label line of the Track tab (EFF-07, board
 * `docs/design/effort-chip/Main.dc.html`), in the place of the effort row. [text] is what it shows ("Effort · target
 * 8", "Effort 8", "Effort"), [description] what TalkBack reads instead ("Effort, not set, target 8"), and [openLabel]
 * what a double tap does ("open the choices"). A tap opens a small pop-up under the chip with the [EffortChoices]
 * named [groupDescription], [selected] chosen and [target] dashed; a choice calls [onSelect] (with null for the chosen
 * one, which clears it) and closes the pop-up, a tap outside closes it without a change.
 */
class EffortChip(
    val text: String,
    val description: String,
    val openLabel: String,
    val selected: Effort?,
    val target: Effort?,
    val groupDescription: String,
    val onSelect: (Effort?) -> Unit,
)

/**
 * The pill of an [EffortChip] and its pop-up. The pill is as high as a [LabelChip]'s (`labelMedium`, 2 dp above and
 * below) and ends in the small down arrow: filled in the accent colour while an effort is chosen, a dashed accent
 * outline while a target waits, else a thin `outline` border. Its tap target is 48 dp high whatever height the line
 * gives it (`requiredHeightIn`), so the line keeps its own height. The pop-up is a Material [DropdownMenu] anchored to
 * the pill: directly under it, its end at the pill's end when it does not fit after the pill's start; whether it is
 * open survives rotation.
 */
@Composable
internal fun EffortChipView(chip: EffortChip) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(
        modifier =
            Modifier
                .requiredHeightIn(min = Spacing.MinTouchTarget)
                .widthIn(min = Spacing.MinTouchTarget),
        contentAlignment = Alignment.Center,
    ) {
        // The touch target and what TalkBack reads: one button with the chip's state. The pill drawn over it has no
        // input of its own, so a tap on it reaches this box; its text is hidden from TalkBack.
        Box(
            modifier =
                Modifier
                    .matchParentSize()
                    .clickable(role = Role.Button, onClickLabel = chip.openLabel) { open = true }
                    .clearAndSetSemantics {
                        contentDescription = chip.description
                        role = Role.Button
                        onClick(label = chip.openLabel) {
                            open = true
                            true
                        }
                    },
        )
        // The menu anchors to this box, the pill itself, so it opens directly under what was drawn.
        Box {
            EffortPill(chip)
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                EffortChoices(
                    selected = chip.selected,
                    onSelect = {
                        chip.onSelect(it)
                        open = false
                    },
                    groupDescription = chip.groupDescription,
                    modifier = Modifier.padding(horizontal = Spacing.Sm),
                    target = chip.target,
                )
            }
        }
    }
}

@Composable
private fun EffortPill(chip: EffortChip) {
    val colors = MaterialTheme.colorScheme
    val chosen = chip.selected != null
    val outline =
        when {
            chosen -> Modifier
            chip.target != null -> Modifier.dashedPill(colors.primary)
            else -> Modifier.border(1.dp, colors.outline, CircleShape)
        }
    val content = if (chosen) colors.onPrimary else colors.primary
    Row(
        modifier =
            Modifier
                .clip(CircleShape)
                .background(if (chosen) colors.primary else Color.Transparent)
                .then(outline)
                .padding(start = PILL_PADDING_START, end = PILL_PADDING_END)
                .padding(vertical = PILL_PADDING_VERTICAL),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ARROW_GAP),
    ) {
        Text(
            text = chip.text,
            style = MaterialTheme.typography.labelMedium,
            color = content,
            maxLines = 1,
            modifier = Modifier.semantics { hideFromAccessibility() },
        )
        Icon(
            imageVector = SetsmithIcons.ArrowDropDown,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(ARROW_SIZE),
        )
    }
}

/** A 1 dp dashed outline in [color] just inside the bounds of a fully rounded pill: the target waiting. */
private fun Modifier.dashedPill(color: Color): Modifier =
    drawBehind {
        val stroke = 1.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(stroke / 2, stroke / 2),
            size = Size(size.width - stroke, size.height - stroke),
            cornerRadius = CornerRadius((size.height - stroke) / 2),
            style = dashedStroke(stroke),
        )
    }

// The text's 16 sp line and 2 dp above and below, as a LabelChip, so the pill stays within the label's 20 sp line;
// the arrow's own whitespace stands for most of the room at the end.
private val PILL_PADDING_START = 10.dp
private val PILL_PADDING_END = 4.dp
private val PILL_PADDING_VERTICAL = 2.dp
private val ARROW_GAP = 2.dp
private val ARROW_SIZE = 16.dp
