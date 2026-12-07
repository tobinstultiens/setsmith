package io.github.tobinstultiens.setsmith.feature.settings

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.R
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
import org.robolectric.RuntimeEnvironment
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
    fun `the screen has the sections General, Home screen, Workout and Data`() {
        setContent()

        for (header in listOf("General", "Home screen", "Workout", "Data")) {
            text(header).assertIsDisplayed()
        }
    }

    @Test
    fun `options of the rest timer and the workout timer are not in the list`() {
        setContent()

        text("Data").assertIsDisplayed()
        for (gone in listOf("Rest timer", "Beep volume", "Vibrate", "Start workout timer automatically")) {
            composeRule.onAllNodesWithText(gone).assertCountEquals(0)
        }
        composeRule.onAllNodesWithText("Stop workout timer automatically").assertCountEquals(0)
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
        composeRule.onAllNodesWithText("Saturday (phone default)").assertCountEquals(0)

        text("Units").performClick()
        composeRule.onNodeWithText("Imperial (lb, miles)").performClick()
        assertEquals(UnitSystem.IMPERIAL, runBlocking { settings.unitSystem.first() })
        text("Default weight step").assertIsDisplayed()
        text("5 lb").assertIsDisplayed()
    }

    @Test
    fun `first day of the week, the row says when it is the phone's default and the menu offers it first`() {
        settings.setDeviceWeekStart(WeekStart.SUNDAY)
        setContent()

        text("Sunday (phone default)").assertIsDisplayed()
        text("First day of the week").performClick()
        composeRule.onNodeWithText("Phone default (Sunday)").assertIsDisplayed()
        for (day in listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")) {
            composeRule.onNodeWithText(day).assertIsDisplayed()
        }
    }

    @Test
    fun `first day of the week, a chosen day replaces the summary and phone default returns to it`() {
        settings.setDeviceWeekStart(WeekStart.SUNDAY)
        setContent()

        text("First day of the week").performClick()
        composeRule.onNodeWithText("Friday").performClick()
        assertEquals(WeekStart.FRIDAY, runBlocking { settings.weekStartChoice.first() })
        text("Friday").assertIsDisplayed()
        composeRule.onAllNodesWithText("Sunday (phone default)").assertCountEquals(0)

        text("First day of the week").performClick()
        composeRule.onNodeWithText("Phone default (Sunday)").performClick()
        assertEquals(null, runBlocking { settings.weekStartChoice.first() })
        text("Sunday (phone default)").assertIsDisplayed()
    }

    @Test
    fun `first day of the week, the phone default follows a change of the phone while the screen is open`() {
        setContent()
        text("Monday (phone default)").assertIsDisplayed()

        settings.setDeviceWeekStart(WeekStart.SATURDAY)
        composeRule.waitForIdle()

        text("Saturday (phone default)").assertIsDisplayed()
    }

    private fun openDialog(row: String) {
        text(row).performClick()
    }

    private fun field(label: String) = composeRule.onNode(hasContentDescription(label) and hasSetTextAction())

    @Test
    fun `general, a number setting is a row with its value and unit, with no text field in the list`() {
        setContent()

        text("Default weight step").assertIsDisplayed()
        text("2.5 kg").assertIsDisplayed()
        text("Default bar weight").assertIsDisplayed()
        text("20 kg").assertIsDisplayed()
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
    }

    @Test
    fun `general, the increment dialog stores a valid number with OK`() {
        setContent()

        openDialog("Default weight step")
        field("Default weight step").performTextClearance()
        field("Default weight step").performTextInput("1.25")
        composeRule.onNodeWithText("OK").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(1.25, runBlocking { settings.weightIncrement(UnitSystem.METRIC).first() }, 0.0)
        text("1.25 kg").assertIsDisplayed()
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
    }

    @Test
    fun `general, an invalid number shows the error and keeps OK disabled, so the last value stays`() {
        setContent()

        openDialog("Default weight step")
        field("Default weight step").performTextClearance()
        composeRule.onNodeWithText("Enter a number above zero, up to 1000.").assertIsDisplayed()
        composeRule.onNodeWithText("OK").assertIsNotEnabled()
        field("Default weight step").performTextInput("0")
        composeRule.onNodeWithText("OK").assertIsNotEnabled()
        field("Default weight step").performTextClearance()
        field("Default weight step").performTextInput("1000.5")
        composeRule.onNodeWithText("OK").assertIsNotEnabled()

        assertEquals(2.5, runBlocking { settings.weightIncrement(UnitSystem.METRIC).first() }, 0.0)
    }

    @Test
    fun `general, Cancel closes the dialog without storing what was typed`() {
        setContent()

        openDialog("Default weight step")
        field("Default weight step").performTextClearance()
        field("Default weight step").performTextInput("7")
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()

        assertEquals(2.5, runBlocking { settings.weightIncrement(UnitSystem.METRIC).first() }, 0.0)
        text("2.5 kg").assertIsDisplayed()
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
    }

    @Test
    fun `general, the default bar weight is stored when valid and the plates row opens the plate list`() {
        setContent()

        openDialog("Default bar weight")
        field("Default bar weight").performTextClearance()
        field("Default bar weight").performTextInput("15")
        composeRule.onNodeWithText("OK").performClick()
        composeRule.waitForIdle()
        assertEquals(15.0, runBlocking { settings.defaultBarWeight(UnitSystem.METRIC).first() }, 0.0)
        text("15 kg").assertIsDisplayed()

        openDialog("Default bar weight")
        field("Default bar weight").performTextClearance()
        composeRule.onNodeWithText("OK").assertIsNotEnabled()
        composeRule.onNodeWithText("Cancel").performClick()
        assertEquals(15.0, runBlocking { settings.defaultBarWeight(UnitSystem.METRIC).first() }, 0.0)

        text("Weights, colours and quantities for the plate calculator.").performClick()
        assertEquals(listOf<NavKey>(PlatesKey()), opened)
    }

    @Test
    fun `general, a number setting's dialog shows its title once and the field is still announced by it`() {
        setContent()

        openDialog("Default bar weight")

        // The row's title and the dialog's title; the field has no visible label of its own.
        composeRule.onAllNodesWithText("Default bar weight").assertCountEquals(2)
        // Its unit stays after the number, and a screen reader announces the field by the title.
        composeRule.onNode(hasText("kg") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        field("Default bar weight").assertExists()
    }

    @Test
    fun `the rep cap's title keeps estimated and 1RM together`() {
        val title = RuntimeEnvironment.getApplication().getString(R.string.settings_rep_cap)

        assertEquals("Most reps for the estimated 1RM", title)
        assertEquals(false, title.contains("estimated 1RM"))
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
        composeRule.onAllNodesWithText("Needs \"Mark sets complete\"").assertCountEquals(1)

        text("Mark sets complete").performClick()
        assertEquals(true, runBlocking { settings.markSetsComplete.first() })
        text("Auto-select next set").assertIsEnabled().performClick()
        text("Skip empty days").performClick()

        assertEquals(true, runBlocking { settings.autoSelectNextSet.first() })
        assertEquals(true, runBlocking { settings.skipEmptyDays.first() })
    }

    @Test
    fun `workout, Track effort is a switch with its scale, after Skip empty days and before the records (EFF-02)`() {
        setContent()

        val summary = "A row of 6 to 10 under the reps. 10 is nothing left, 8 is two more reps possible."
        text("Track effort").assertIsOn()
        composeRule.onNodeWithText(summary).assertExists()
        val tops =
            listOf("Skip empty days", "Track effort", "Track personal records").map {
                composeRule.onNodeWithText(it).getUnclippedBoundsInRoot().top
            }
        assertEquals(tops.sorted(), tops)

        text("Track effort").performClick()

        assertEquals(false, runBlocking { settings.trackEffort.first() })
        text("Track effort").assertIsOff()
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
