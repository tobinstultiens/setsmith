package io.github.tobinstultiens.setsmith.feature.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.navigation.BackupKey
import io.github.tobinstultiens.setsmith.navigation.ExportKey
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `the entries open backup and restore and the CSV export, and back leaves`() {
        val opened = mutableListOf<NavKey>()
        var backs = 0
        composeRule.setContent {
            SetsmithTheme { SettingsRoute(onNavigate = { opened += it }, onBack = { backs++ }) }
        }

        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        composeRule.onNodeWithText("Backup and restore").performClick()
        assertEquals(listOf<NavKey>(BackupKey), opened)

        composeRule.onNodeWithText("Export to CSV").performClick()
        assertEquals(listOf<NavKey>(BackupKey, ExportKey), opened)

        composeRule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
    }
}
