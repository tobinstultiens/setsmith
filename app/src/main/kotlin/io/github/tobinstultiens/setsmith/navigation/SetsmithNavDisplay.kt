package io.github.tobinstultiens.setsmith.navigation

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute

/** Root navigation display: owns the back stack and maps each key to its screen. */
@Composable
fun SetsmithNavDisplay() {
    val backStack = rememberNavBackStack(HomeKey)
    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider =
            entryProvider {
                entry<HomeKey> { HomeRoute() }
            },
    )
}
