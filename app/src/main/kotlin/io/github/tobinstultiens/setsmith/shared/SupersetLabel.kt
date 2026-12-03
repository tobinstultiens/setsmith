package io.github.tobinstultiens.setsmith.shared

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * A superset (LOG-11) as the home screen and the training screen's "Exercises" sheet show it: its [name], its
 * [color] (an ARGB palette colour) and its members in the day's order.
 */
data class SupersetLabel(
    val id: Long,
    val name: String,
    val color: Int,
    val exerciseIds: List<Long>,
) {
    companion object {
        fun of(superset: Superset) = SupersetLabel(superset.id, superset.name, superset.color, superset.exerciseIds)
    }
}

/** The width of the bar beside the exercises of a superset. */
val SupersetBarWidth = 4.dp

/** The test tag of the name row of the superset [supersetId]. */
fun supersetHeaderTag(supersetId: Long) = "superset-header-$supersetId"

/** The test tag of the bar beside the exercise [exerciseId] of a superset. */
fun supersetBarTag(exerciseId: Long) = "superset-bar-$exerciseId"

/**
 * Draws the vertical bar of a superset in [color] along the start edge of the content, beside each of its exercises.
 * The colour is never the only sign: the name is shown above the first member, and TalkBack reads it.
 */
fun Modifier.supersetBar(color: Int?): Modifier =
    if (color == null) {
        this
    } else {
        // Drawn over the content so a row's own background does not hide it; rows keep their start padding clear.
        drawWithContent {
            drawContent()
            val width = SupersetBarWidth.toPx()
            val x = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - width
            drawRect(Color(color), topLeft = Offset(x, 0f), size = Size(width, size.height))
        }
    }

/** What TalkBack says of an exercise that is in [superset]: "In superset Arms". */
@Composable
fun supersetMembership(superset: SupersetLabel?): String? =
    superset?.let { stringResource(R.string.superset_in, it.name) }

/**
 * The name row above the first exercise of a superset: a dot in its colour and its name, with the bar beside it. With
 * [onClick] a tap opens the superset's editor. TalkBack reads "Superset Arms, 2 exercises" as a heading.
 */
@Composable
fun SupersetHeader(
    superset: SupersetLabel,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val description =
        pluralStringResource(
            R.plurals.superset_header_description,
            superset.exerciseIds.size,
            superset.name,
            superset.exerciseIds.size,
        )
    val editLabel = stringResource(R.string.superset_edit_action)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(supersetHeaderTag(superset.id))
                .supersetBar(superset.color)
                .heightIn(min = Spacing.MinTouchTarget),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
                    .heightIn(min = Spacing.MinTouchTarget)
                    .clearAndSetSemantics {
                        contentDescription = description
                        heading()
                        if (onClick != null) {
                            role = Role.Button
                            onClick(label = editLabel) {
                                onClick()
                                true
                            }
                        }
                    }.padding(horizontal = Spacing.Lg, vertical = Spacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            Box(Modifier.size(Spacing.Sm).clip(CircleShape).drawBehind { drawRect(Color(superset.color)) })
            Text(
                text = superset.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        trailing?.invoke()
    }
}
