package io.github.tobinstultiens.setsmith.feature.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.navigation.BackupKey
import io.github.tobinstultiens.setsmith.navigation.ExportKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val viewModel = SettingsViewModel(settings, workouts.rebuildRecords())

    @Test
    fun `the week start is chosen from the row and stored`() {
        composeRule.setContent {
            SetsmithTheme {
                SettingsRoute(onNavigate = {}, onBack = {}, viewModel = viewModel)
            }
        }

        composeRule.onNodeWithText("First day of the week").assertIsDisplayed()
        composeRule.onNodeWithText("Monday").assertIsDisplayed()
        composeRule.onNodeWithText("First day of the week").performClick()
        composeRule.onNodeWithText("Saturday").performClick()

        composeRule.onNodeWithText("Saturday").assertIsDisplayed()
        assertEquals(WeekStart.SATURDAY, runBlocking { settings.weekStart.first() })
    }

    @Test
    fun `the entries open backup and restore and the CSV export, and back leaves`() {
        val opened = mutableListOf<NavKey>()
        var backs = 0
        composeRule.setContent {
            SetsmithTheme {
                SettingsRoute(
                    onNavigate = { opened += it },
                    onBack = { backs++ },
                    viewModel = viewModel,
                )
            }
        }

        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        composeRule.onNodeWithText("Backup and restore").performClick()
        assertEquals(listOf<NavKey>(BackupKey), opened)

        composeRule.onNodeWithText("Export to CSV").performClick()
        assertEquals(listOf<NavKey>(BackupKey, ExportKey), opened)

        composeRule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
    }

    @Test
    fun `the two completion switches are stored, and the second is only offered while the first is on`() {
        composeRule.setContent {
            SetsmithTheme { SettingsRoute(onNavigate = {}, onBack = {}, viewModel = viewModel) }
        }

        composeRule.onNodeWithText("Mark sets complete").assertIsDisplayed()
        composeRule.onNodeWithText("Auto-select next set").assertDoesNotExist()

        composeRule.onNodeWithText("Mark sets complete").performClick()
        assertEquals(true, runBlocking { settings.markSetsComplete.first() })
        composeRule.onNodeWithText("Auto-select next set").assertIsDisplayed().performClick()
        assertEquals(true, runBlocking { settings.autoSelectNextSet.first() })

        // Off again: the second row disappears but its choice is kept.
        composeRule.onNodeWithText("Mark sets complete").performClick()
        composeRule.onNodeWithText("Auto-select next set").assertDoesNotExist()
        assertEquals(true, runBlocking { settings.autoSelectNextSet.first() })
        composeRule.onNodeWithText("Mark sets complete").performClick()
        composeRule.onNodeWithText("Auto-select next set").assertIsDisplayed()
    }
}
