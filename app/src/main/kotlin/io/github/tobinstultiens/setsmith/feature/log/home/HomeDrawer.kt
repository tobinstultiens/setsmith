package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.activity.compose.BackHandler
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import io.github.tobinstultiens.setsmith.core.ui.theme.drawerScrimColor
import io.github.tobinstultiens.setsmith.navigation.AppDrawerSheet
import io.github.tobinstultiens.setsmith.navigation.DrawerDestination
import kotlinx.coroutines.launch

/**
 * The modal navigation drawer around the home screen (UI-02). It opens from the menu icon of the top bar
 * (the content gets the function that opens it) and closes with Back, a tap on the scrim, a swipe back towards the edge, or the
 * choice of an item, which then goes to [onItemClick] (the workout log, the open area, only closes it).
 *
 * It does not open by swiping from the edge: the home screen's own swipe between days uses the whole width, the
 * drawer's drag would take every swipe to the right, and on Android 10 and later the system's Back gesture owns the
 * strip at the edge of the screen. So `gesturesEnabled` is on only while the drawer is open, to drag it shut.
 *
 * The state is saved with the screen (it survives rotation); choosing an item shuts the drawer without animation
 * before navigating, so the home screen is not restored with it open when the user comes back.
 */
@Composable
internal fun HomeDrawer(
    onItemClick: (DrawerDestination) -> Unit,
    content: @Composable (openDrawer: () -> Unit) -> Unit,
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    // Back closes an open drawer. The drawer has a handler of its own (with the predictive back animation); this one
    // is registered first, so that one wins where it works, and the drawer is shut by Back everywhere.
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
    ModalNavigationDrawer(
        drawerContent = {
            AppDrawerSheet(
                current = DrawerDestination.WorkoutLog,
                onItemClick = { destination ->
                    scope.launch {
                        if (destination == DrawerDestination.WorkoutLog) {
                            drawerState.close()
                        } else {
                            drawerState.snapTo(DrawerValue.Closed)
                            onItemClick(destination)
                        }
                    }
                },
            )
        },
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        scrimColor = drawerScrimColor,
        content = { content { scope.launch { drawerState.open() } } },
    )
}
