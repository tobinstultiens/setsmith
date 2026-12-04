package io.github.tobinstultiens.setsmith.feature.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** The personal record rows of the settings screen (PRG-02), now in its Workout section. */
@Config(qualifiers = "w400dp-h900dp")
@RunWith(RobolectricTestRunner::class)
class SettingsRecordsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val fixture = SettingsFixture()
    private val settings = fixture.settings
    private val workouts = fixture.workouts
    private val viewModel = fixture.viewModel()

    private fun setContent() {
        composeRule.setContent {
            SetsmithTheme { SettingsRoute(onNavigate = {}, onBack = {}, viewModel = viewModel) }
        }
    }

    @Test
    fun `track personal records is on by default and the row switches it off and on`() {
        setContent()

        composeRule.onNodeWithText("Track personal records").performScrollTo().assertIsDisplayed()
        assertEquals(true, runBlocking { settings.trackPersonalRecords.first() })

        composeRule.onNodeWithText("Track personal records").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(false, runBlocking { settings.trackPersonalRecords.first() })

        composeRule.onNodeWithText("Track personal records").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(true, runBlocking { settings.trackPersonalRecords.first() })
    }

    @Test
    fun `the rep cap is 15 by default, steps down and up and stays between 1 and 15`() {
        setContent()
        composeRule.onNodeWithText("15 reps").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Increase the rep cap").assertIsNotEnabled()

        composeRule.onNodeWithContentDescription("Decrease the rep cap").performClick()
        composeRule.onNodeWithText("14 reps").assertIsDisplayed()
        assertEquals(14, runBlocking { settings.recordRepCap.first() })

        repeat(13) { composeRule.onNodeWithContentDescription("Decrease the rep cap").performClick() }
        composeRule.onNodeWithText("1 rep").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Decrease the rep cap").assertIsNotEnabled()
        assertEquals(1, runBlocking { settings.recordRepCap.first() })
    }

    @Test
    fun `recalculate rebuilds the marks and reports when it is done`() {
        runBlocking {
            workouts.addSet(WorkoutSet(exerciseId = 1, date = LocalDate.of(2026, 12, 2), weightKg = 80.0, reps = 5))
        }
        setContent()

        composeRule.onNodeWithText("Recalculate personal records").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Personal records recalculated (1 marks changed)").assertIsDisplayed()
        assertEquals(listOf(true), workouts.allSets.map { it.isPersonalRecord })
    }
}
