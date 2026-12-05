package io.github.tobinstultiens.setsmith.feature.settings

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.SetsShown
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.navigation.BackupKey
import io.github.tobinstultiens.setsmith.navigation.DeleteHistoryKey
import io.github.tobinstultiens.setsmith.navigation.ExportKey
import io.github.tobinstultiens.setsmith.navigation.PlatesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The main flow of the settings screen (SET-01): one change per section is stored, dependants are disabled. */
@Config(qualifiers = "w400dp-h900dp")
@RunWith(RobolectricTestRunner::class)
class SettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val fixture = SettingsFixture()
    private val settings = fixture.settings
    private val viewModel = fixture.viewModel()
    private val opened = mutableListOf<NavKey>()
    private var backs = 0

    private fun setContent() {
        composeRule.setContent {
            SetsmithTheme {
                SettingsRoute(onNavigate = { opened += it }, onBack = { backs++ }, viewModel = viewModel)
            }
        }
    }

    private fun text(text: String) = composeRule.onNodeWithText(text).performScrollTo()

    @Test
    fun `the screen has the sections General, Home screen, Workout, Rest timer and Data`() {
        setContent()

        for (header in listOf("General", "Home screen", "Workout", "Rest timer", "Data")) {
            text(header).assertIsDisplayed()
        }
    }

    @Test
    fun `general, a choice is stored and shown, and a unit change shows the other unit's increment`() {
        setContent()

        text("Theme").performClick()
        composeRule.onNodeWithText("Dark").performClick()
        assertEquals(ThemeMode.DARK, runBlocking { settings.themeMode.first() })

        text("First day of the week").performClick()
        composeRule.onNodeWithText("Saturday").performClick()
        assertEquals(WeekStart.SATURDAY, runBlocking { settings.weekStart.first() })
        text("Saturday").assertIsDisplayed()

        text("Units").performClick()
        composeRule.onNodeWithText("Imperial (lb, miles)").performClick()
        assertEquals(UnitSystem.IMPERIAL, runBlocking { settings.unitSystem.first() })
        text("Default weight increment (lb)").assertIsDisplayed()
    }

    @Test
    fun `general, the increment is stored when valid and shows an error and keeps the last value otherwise`() {
        setContent()
        val field = composeRule.onNodeWithText("Default weight increment (kg)")

        field.performScrollTo().performTextClearance()
        field.performTextInput("1.25")
        composeRule.waitForIdle()
        assertEquals(1.25, runBlocking { settings.weightIncrement(UnitSystem.METRIC).first() }, 0.0)

        field.performTextClearance()
        composeRule.waitForIdle()
        text("Enter a number above zero, up to 1000.").assertIsDisplayed()
        assertEquals(1.25, runBlocking { settings.weightIncrement(UnitSystem.METRIC).first() }, 0.0)

        field.performTextInput("0")
        composeRule.waitForIdle()
        text("Enter a number above zero, up to 1000.").assertIsDisplayed()
        assertEquals(1.25, runBlocking { settings.weightIncrement(UnitSystem.METRIC).first() }, 0.0)
    }

    @Test
    fun `general, the default bar weight is stored when valid and the plates row opens the plate list`() {
        setContent()
        val field = composeRule.onNodeWithText("Default bar weight (kg)")

        field.performScrollTo().performTextClearance()
        field.performTextInput("15")
        composeRule.waitForIdle()
        assertEquals(15.0, runBlocking { settings.defaultBarWeight(UnitSystem.METRIC).first() }, 0.0)

        field.performTextClearance()
        composeRule.waitForIdle()
        text("Enter a number above zero, up to 1000.").assertIsDisplayed()
        assertEquals(15.0, runBlocking { settings.defaultBarWeight(UnitSystem.METRIC).first() }, 0.0)

        text("Weights, colours and quantities for the plate calculator.").performClick()
        assertEquals(listOf<NavKey>(PlatesKey()), opened)
    }

    @Test
    fun `general, keep screen on and confirm before exit are switches that read as on and off`() {
        setContent()

        text("Keep screen on").performClick()
        text("Confirm before exit").performClick()

        assertEquals(true, runBlocking { settings.keepScreenOn.first() })
        assertEquals(true, runBlocking { settings.confirmBeforeExit.first() })
        text("Keep screen on").performClick()
        assertEquals(false, runBlocking { settings.keepScreenOn.first() })
    }

    @Test
    fun `home screen, the sets shown choice is disabled with a reason until a number of sets is chosen`() {
        setContent()

        text("Which sets are shown").assertIsNotEnabled()
        text("Choose a number of sets above first").assertIsDisplayed()

        text("Sets shown per exercise").performClick()
        composeRule.onNodeWithText("3 sets").performClick()
        assertEquals(3, runBlocking { settings.homeDisplayOptions.first().maxSets })

        text("Which sets are shown").assertIsEnabled().performClick()
        composeRule.onNodeWithText("The last sets").performClick()
        assertEquals(SetsShown.LAST, runBlocking { settings.homeDisplayOptions.first().setsShown })

        text("Show category name").performClick()
        assertEquals(false, runBlocking { settings.homeDisplayOptions.first().showCategoryName })
    }

    @Test
    fun `workout, the dependent options are disabled with a reason while Mark sets complete is off`() {
        setContent()

        text("Auto-select next set").assertIsNotEnabled()
        text("Stop workout timer automatically").assertIsNotEnabled()
        composeRule.onAllNodesWithText("Needs \"Mark sets complete\"").assertCountEquals(2)

        text("Mark sets complete").performClick()
        assertEquals(true, runBlocking { settings.markSetsComplete.first() })
        text("Auto-select next set").assertIsEnabled().performClick()
        text("Stop workout timer automatically").assertIsEnabled().performClick()
        text("Start workout timer automatically").performClick()
        text("Skip empty days").performClick()

        assertEquals(true, runBlocking { settings.autoSelectNextSet.first() })
        assertEquals(true, runBlocking { settings.workoutTimerOptions.first().autoStop })
        assertEquals(true, runBlocking { settings.workoutTimerOptions.first().autoStart })
        assertEquals(true, runBlocking { settings.skipEmptyDays.first() })
    }

    @Test
    fun `rest timer, the volume is disabled with a reason while beep is off`() {
        setContent()

        text("Beep volume").assertIsEnabled()
        text("80%").assertIsDisplayed()
        text("Beep").performClick()
        assertEquals(false, runBlocking { settings.restTimerOptions.first().beep })

        text("Beep volume").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Lower the beep volume").assertIsNotEnabled()
        text("Needs \"Beep\"").assertIsDisplayed()

        text("Beep").performClick()
        composeRule.onNodeWithContentDescription("Lower the beep volume").performScrollTo().performClick()
        assertEquals(70, runBlocking { settings.restTimerOptions.first().beepVolumePercent })
        text("Start automatically").performClick()
        text("Vibrate").performClick()
        assertEquals(true, runBlocking { settings.restTimerOptions.first().autoStart })
        assertEquals(false, runBlocking { settings.restTimerOptions.first().vibrate })
    }

    @Test
    fun `an option changed in the rest timer panel or the timer menu shows here, and the other way round`() {
        setContent()

        // The panel and the menu write the same stored options through the same repository calls.
        runBlocking {
            settings.setRestTimerOptions(RestTimerOptions(autoStart = true, vibrate = true, beep = true, 30))
        }
        composeRule.waitForIdle()
        text("30%").assertIsDisplayed()

        text("Beep volume").performClick()
        composeRule.onNodeWithContentDescription("Raise the beep volume").performClick()
        assertEquals(40, runBlocking { settings.restTimerOptions.first().beepVolumePercent })
        assertEquals(true, runBlocking { settings.restTimerOptions.first().autoStart })
    }

    @Test
    fun `data, the rows open backup, automatic backup, export and delete history, and back leaves`() {
        setContent()

        text("Backup and restore").performClick()
        text("Automatic backup").performClick()
        text("Export to CSV").performClick()
        text("Delete workout history").performClick()
        composeRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(listOf<NavKey>(BackupKey, BackupKey, ExportKey, DeleteHistoryKey), opened)
        assertEquals(1, backs)
    }

    @Test
    fun `exercise options are on the screen too`() {
        setContent()

        // The calendar's display options live in the calendar's overflow menu only (UI-11).
        composeRule.onNodeWithText("One dot per workout day").assertDoesNotExist()
        composeRule.onNodeWithText("List: show category dots").assertDoesNotExist()

        text("Show usage in the exercise list").performClick()

        assertEquals(true, runBlocking { settings.showExerciseUsage.first() })
    }

    @Test
    fun `share options are rows, and a change made elsewhere shows on them`() {
        setContent()

        text("Share workout: include total volume").performClick()
        assertEquals(true, runBlocking { settings.workoutShareOptions.first().includeVolume })

        // The share dialog writes the same stored options.
        runBlocking {
            settings.setWorkoutShareOptions(WorkoutShareOptions(includeVolume = true, includeSetCounts = true))
        }
        composeRule.waitForIdle()
        text("Share workout: include set counts").performClick()
        assertEquals(false, runBlocking { settings.workoutShareOptions.first().includeSetCounts })
    }

    @Test
    fun `the graph switches are gone from Settings, whatever is stored, and the stored choice is left alone`() {
        val stored = GraphOptions(showPoints = false, showTrendLine = true, startAtZero = true)
        runBlocking { settings.setGraphOptions(stored) }
        setContent()

        composeRule.onNodeWithText("Exercises").assertExists()
        composeRule.onNodeWithText("Show usage in the exercise list").assertExists()
        for (label in listOf("Graphs: show points", "Graphs: show trend line", "Graphs: start the y-axis at zero")) {
            composeRule.onNodeWithText(label).assertDoesNotExist()
        }
        assertEquals(stored, runBlocking { settings.graphOptions.first() })
    }
}
