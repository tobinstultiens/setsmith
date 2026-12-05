package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * One exercise of a day (or one day of a routine) as a visually separate block, on a screen that lists several of
 * them: a rounded 12 dp block of the `surface` colour without a shadow, to sit on a `surfaceVariant` page background
 * with [Spacing.Md] around it. At the top, on one line, the category dot ([categoryColor]) and the [name] (one line,
 * an ellipsis when too long), optionally [trailingText] at the end (the mark-complete count "2/3"), then a thin rule,
 * then the [content] (dense `SetColumnsRow`s).
 *
 * [headerAction] ends the header with a control of its own, 48 dp high (the tick box of a tick list), which brings
 * its own padding. [categoryName] (the display option of the home screen) is written after the name in small type. With [onClick] the
 * whole block is the tap target and is read by TalkBack as one button with everything in it (name, category, then the
 * sets); [onLongClick] adds a press and hold (offered as [onLongClickLabel]), and [trailingDescription] is what
 * TalkBack reads with [trailingText] ("2 of 3 sets done" for "2/3");
 * [isSelected] (the selection mode of the home screen) tints it with `primaryContainer` and says "selected". With
 * [supersetColor] a 4 dp bar in that colour runs along the start edge of the block, drawn inside its rounded shape
 * (clipped to it, taking no room, so the block has the same outline and the same start edge for the dot and the name
 * as one without), the sign that the exercise is in a superset; colour is not the only sign, the superset's name is
 * written above its first block by the caller.
 */
@Composable
fun ExerciseBlock(
    name: String,
    categoryColor: Color?,
    modifier: Modifier = Modifier,
    categoryName: String? = null,
    trailingText: String? = null,
    trailingDescription: String? = null,
    supersetColor: Color? = null,
    headerAction: (@Composable () -> Unit)? = null,
    isSelected: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(Spacing.BlockCorner)
    val tap =
        if (onClick != null) {
            Modifier
                .combinedClickable(
                    role = Role.Button,
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onLongClickLabel = onLongClickLabel,
                ).semantics(mergeDescendants = true) {
                    selected = isSelected
                }
        } else {
            Modifier
        }
    Surface(
        modifier = modifier.fillMaxWidth().clip(shape).then(tap),
        shape = shape,
        color = if (isSelected) colors.primaryContainer else colors.surface,
    ) {
        // The bar is drawn over the content, inside the block's clipped rounded shape: it takes no room, so the dot
        // and the name start where they do in a block without one, and the corners are the same.
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(if (supersetColor != null) Modifier.supersetBar(supersetColor) else Modifier)
                    .padding(bottom = Spacing.Sm),
        ) {
            BlockHeader(name, categoryColor, categoryName, trailingText, trailingDescription, headerAction)
            content()
        }
    }
}

/**
 * Draws the superset bar over the content along the start edge, over the full height (it crosses the rule under the
 * heading, as a bar along the edge does); the block's shape clips its corners.
 */
private fun Modifier.supersetBar(color: Color): Modifier =
    drawWithContent {
        drawContent()
        val width = SUPERSET_BAR_WIDTH.toPx()
        val left = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - width
        drawRect(color = color, topLeft = Offset(left, 0f), size = Size(width, size.height))
    }

@Composable
private fun BlockHeader(
    name: String,
    categoryColor: Color?,
    categoryName: String?,
    trailingText: String?,
    trailingDescription: String?,
    action: (@Composable () -> Unit)?,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = Spacing.Lg, end = if (action != null) Spacing.Sm else Spacing.Lg)
                .padding(vertical = if (action != null) 0.dp else Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        if (categoryColor != null) CategoryMarker(color = categoryColor)
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).semantics { heading() },
            )
            if (categoryName != null) {
                Text(
                    text = categoryName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(CATEGORY_NAME_WEIGHT, fill = false),
                )
            }
        }
        if (trailingText != null) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier =
                    if (trailingDescription != null) {
                        Modifier.semantics { contentDescription = trailingDescription }
                    } else {
                        Modifier
                    },
            )
        }
        action?.invoke()
    }
    HorizontalDivider(
        modifier = Modifier.padding(bottom = Spacing.Xs),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

/** The category name gives way to the exercise name first: it takes up to this share of what the name takes. */
private const val CATEGORY_NAME_WEIGHT = 0.6f

/** The width of the superset bar along the start edge of a block. */
private val SUPERSET_BAR_WIDTH = 4.dp
