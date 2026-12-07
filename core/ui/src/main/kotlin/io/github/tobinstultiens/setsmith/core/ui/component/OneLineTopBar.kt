package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * The top bar of every screen: always 56 dp high (plus the status bar, see [windowInsets]), with the [title] on one
 * line and an ellipsis where it does not fit, whatever its length, the font size or the number of icons.
 *
 * From the start: the [navigationIcon] slot (a 48 dp button such as back or the menu that opens the drawer), the
 * title, at most [TOP_BAR_MAX_ACTIONS] icon [actions] and the [overflow] slot (the caller's more button with its
 * menu). No text buttons: an action that has no icon belongs in the overflow menu. With [onTitleClick] the title is a
 * button with a caret after it (a title that opens a list, such as the day's exercises or the routines); TalkBack
 * reads it as [titleClickLabel], for example "Bench Press, show today's exercises". The optional [subtitle] is a small
 * line under the title (the exercise's category on the progress screen); it takes the 16 dp that a 56 dp bar has left
 * under the title, so it is one line of small type and not for a bar whose title is a button; TalkBack reads the
 * title and the subtitle as one item, "Barbell Bench Press, Chest" ([subtitleDescription] is the subtitle's text).
 */
@Composable
fun OneLineTopBar(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    onTitleClick: (() -> Unit)? = null,
    titleClickLabel: String? = null,
    actions: List<TopBarAction> = emptyList(),
    overflow: (@Composable () -> Unit)? = null,
    subtitle: (@Composable () -> Unit)? = null,
    subtitleDescription: String? = null,
    windowInsets: WindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
) {
    require(actions.size <= TOP_BAR_MAX_ACTIONS) { "A top bar has at most $TOP_BAR_MAX_ACTIONS icon actions" }
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier.windowInsetsPadding(windowInsets).height(Spacing.TopBarHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (navigationIcon != null) navigationIcon() else Box(Modifier.padding(start = Spacing.Lg))
            Column(
                // With a subtitle the title and the subtitle are one stop: "Barbell Bench Press, Chest".
                modifier =
                    Modifier
                        .weight(1f)
                        .then(
                            if (subtitle == null) {
                                Modifier
                            } else {
                                Modifier.semantics(mergeDescendants = true) {
                                    if (subtitleDescription != null) {
                                        contentDescription = "$title, $subtitleDescription"
                                    }
                                }
                            },
                        ),
                verticalArrangement = Arrangement.Center,
            ) {
                Title(
                    title,
                    onTitleClick,
                    titleClickLabel,
                    compact = onTitleClick != null || actions.size >= TOP_BAR_COMPACT_TITLE_ACTIONS,
                    Modifier,
                )
                subtitle?.invoke()
            }
            for (action in actions) {
                ActionButton(action)
            }
            overflow?.invoke()
        }
    }
}

@Composable
private fun ActionButton(action: TopBarAction) {
    if (action.text == null) {
        IconButton(
            onClick = action.onClick,
            enabled = action.enabled,
            modifier =
                if (action.stateDescription == null) {
                    Modifier
                } else {
                    Modifier.semantics(mergeDescendants = true) { stateDescription = action.stateDescription }
                },
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = action.description,
                tint = action.tint.takeOrElse { LocalContentColor.current },
            )
        }
    } else {
        Box(
            modifier =
                Modifier
                    .defaultMinSize(minWidth = Spacing.MinTouchTarget, minHeight = Spacing.MinTouchTarget)
                    .clickable(role = Role.Button, onClick = action.onClick)
                    .padding(horizontal = Spacing.Xs)
                    .semantics { contentDescription = action.description },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = action.text,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = TABULAR_FIGURES),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private const val TABULAR_FIGURES = "tnum"

/** Three icons or a title button leave the title little width, so it uses the 16 sp title size, not 20 sp. */
private const val TOP_BAR_COMPACT_TITLE_ACTIONS = 3
private val CARET_SIZE = 20.dp

@Composable
private fun Title(
    title: String,
    onClick: (() -> Unit)?,
    clickLabel: String?,
    compact: Boolean,
    modifier: Modifier,
) {
    val text: @Composable RowScope.() -> Unit = {
        Text(
            text = title,
            style =
                if (compact) {
                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.sp)
                } else {
                    MaterialTheme.typography.titleLarge
                },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
    if (onClick == null) {
        Row(modifier = modifier.semantics { heading() }, verticalAlignment = Alignment.CenterVertically) { text() }
    } else {
        Row(
            modifier =
                modifier
                    .heightIn(min = Spacing.MinTouchTarget)
                    .clickable(role = Role.Button, onClickLabel = clickLabel, onClick = onClick)
                    .semantics { heading() },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            text()
            Icon(
                imageVector = SetsmithIcons.ArrowDropDown,
                contentDescription = null,
                modifier = Modifier.size(CARET_SIZE),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun OneLineTopBarPreview() {
    SetsmithTheme {
        Surface {
            Column {
                OneLineTopBar(
                    title = "Setsmith",
                    navigationIcon = { IconButton(onClick = {}) { Icon(SetsmithIcons.Menu, "Open navigation") } },
                    actions = listOf(TopBarAction(SetsmithIcons.Calendar, "Calendar") {}),
                    overflow = { IconButton(onClick = {}) { Icon(SetsmithIcons.MoreVert, "More") } },
                )
                OneLineTopBar(
                    title = "Barbell Bench Press with a very long name that does not fit",
                    navigationIcon = { IconButton(onClick = {}) { Icon(SetsmithIcons.ArrowBack, "Back") } },
                    onTitleClick = {},
                    actions =
                        listOf(
                            TopBarAction(SetsmithIcons.Timer, "Rest timer") {},
                            TopBarAction(SetsmithIcons.Trophy, "Records") {},
                            TopBarAction(SetsmithIcons.Notes, "Notes") {},
                        ),
                    overflow = { IconButton(onClick = {}) { Icon(SetsmithIcons.MoreVert, "Calculators") } },
                )
            }
        }
    }
}
