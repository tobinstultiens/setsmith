package io.github.tobinstultiens.setsmith.navigation

import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo

/** Opens the navigation drawer of the home screen with its menu icon. */
internal fun ComposeContentTestRule.openDrawer() {
    onNodeWithContentDescription("Open navigation").performClick()
}

/** Opens the drawer of the home screen and taps the item with [label]: how a test gets to an area of the app. */
internal fun ComposeContentTestRule.openFromDrawer(label: String) {
    openDrawer()
    onNodeWithText(label).performScrollTo().performClick()
}
