package io.github.tobinstultiens.setsmith.navigation

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.core.ui.theme.drawerSelectedOutlineColor

/**
 * The sheet of the modal navigation drawer: the app's name, then one 52 dp row per area (icon and label) with a
 * divider before the last two. [current] is marked: its row is tinted, its label is bold and TalkBack reads it as
 * selected (the row is a tab). TalkBack announces the sheet as "Navigation" when it opens.
 */
@Composable
fun AppDrawerSheet(
    current: DrawerDestination,
    onItemClick: (DrawerDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.drawer_title)
    ModalDrawerSheet(
        modifier = modifier.width(DRAWER_WIDTH).semantics { paneTitle = title },
        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        drawerTonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(bottom = Spacing.Md)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier =
                    Modifier
                        .padding(start = Spacing.Xl + Spacing.Xs, top = Spacing.Lg + Spacing.Xs, bottom = Spacing.Lg)
                        .semantics { heading() },
            )
            for (destination in DrawerDestination.entries) {
                if (destination == DrawerDestination.Backup) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = Spacing.Xl + Spacing.Xs, vertical = Spacing.Sm),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                DrawerItem(destination, selected = destination == current, onClick = { onItemClick(destination) })
            }
        }
    }
}

@Composable
private fun DrawerItem(
    destination: DrawerDestination,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    NavigationDrawerItem(
        label = { Text(stringResource(destination.label), fontWeight = if (selected) FontWeight.Bold else null) },
        selected = selected,
        onClick = onClick,
        icon = { Icon(destination.icon, contentDescription = null) },
        modifier =
            Modifier
                .padding(NavigationDrawerItemDefaults.ItemPadding)
                .height(DRAWER_ITEM_HEIGHT)
                .then(if (selected) Modifier.border(1.dp, drawerSelectedOutlineColor, CircleShape) else Modifier),
        colors =
            NavigationDrawerItemDefaults.colors(
                selectedContainerColor = colors.primaryContainer,
                selectedIconColor = colors.primary,
                selectedTextColor = colors.primary,
                unselectedIconColor = colors.onSurface,
                unselectedTextColor = colors.onSurface,
            ),
    )
}

/** The width of the sheet, as in the example screen. */
private val DRAWER_WIDTH = 304.dp

/** The height of a row: above the 48 dp touch target, as in the example screen. */
private val DRAWER_ITEM_HEIGHT = 52.dp

@PreviewLightDark
@Composable
private fun AppDrawerSheetPreview() {
    SetsmithTheme {
        AppDrawerSheet(current = DrawerDestination.WorkoutLog, onItemClick = {})
    }
}
