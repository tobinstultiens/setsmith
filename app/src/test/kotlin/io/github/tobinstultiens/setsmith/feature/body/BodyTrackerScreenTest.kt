package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryAge
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryChange
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEffect
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeMeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalDateTime

/** The body tracker screen: its three tabs, the Track list and the way from a row to an entry and back (UI-10). */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class BodyTrackerScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val repository = FakeMeasurementRepository()
    private val settings = FakeSettingsRepository()

    private val clock = fixedClock("2026-12-02T07:30:00Z")
    private val fakeViewModels = FakeBodyTrackerViewModels(repository, settings, clock)
    private val today = LocalDate.of(2026, 12, 2)

    private fun openTrackerFromDrawer() = composeRule.openBodyTrackerFromHomeMenu(fakeViewModels, settings, clock)

    private fun add(
        measurementId: Long,
        date: LocalDate,
        value: Double,
    ) = runBlocking {
        repository.saveEntry(
            MeasurementEntry(measurementId = measurementId, dateTime = date.atTime(7, 30), value = value),
        )
    }

    @Test
    fun `the tracker has the tabs Track, History and Graph and the top bar has back, the title and one icon`() {
        openTrackerFromDrawer()

        composeRule.onNodeWithText("Track").assertIsSelected()
        composeRule.onNodeWithText("History").assertIsNotSelected()
        composeRule.onNodeWithText("Graph").assertIsNotSelected()
        composeRule.onNodeWithContentDescription("Back").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Manage measurements").assertIsDisplayed()
        // No text button for the history, and no overflow menu.
        composeRule.onNodeWithContentDescription("More options").assertDoesNotExist()

        composeRule.onNodeWithText("History").performClick()
        composeRule.onNodeWithText("History").assertIsSelected()
        composeRule.onNodeWithText("Measurement").assertIsDisplayed()
        composeRule.onNodeWithText("Graph").performClick()
        composeRule.onNodeWithText("Graph").assertIsSelected()
        composeRule.onNodeWithText("Track").performClick()
        composeRule.onNodeWithText("Body Weight").assertIsDisplayed()
    }

    @Test
    fun `the selected tab survives rotation`() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            SetsmithTheme {
                BodyTrackerRoute(
                    fakeViewModels.tracker(),
                    fakeViewModels.history(),
                    fakeViewModels.graph(),
                    onNavigate = {},
                    onBack = {},
                )
            }
        }
        composeRule.onNodeWithText("Graph").performClick()
        composeRule.onNodeWithText("Graph").assertIsSelected()

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("Graph").assertIsSelected()
        composeRule.onNodeWithText("Track").assertIsNotSelected()
    }

    @Test
    fun `back leaves the body tracker from any tab`() {
        openTrackerFromDrawer()
        composeRule.onNodeWithText("History").performClick()
        composeRule.onNodeWithText("Graph").performClick()

        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithText("Graph").assertDoesNotExist()
        composeRule.onNodeWithText("Track").assertDoesNotExist()
    }

    @Test
    fun `a row without an entry says so and one with an entry shows its age and value, no change yet`() {
        add(1, today, 81.5)
        openTrackerFromDrawer()

        composeRule
            .onNodeWithTag(trackRowTag(1))
            .assertTextContains("Body Weight")
            .assertTextContains("today")
            .assertTextContains("81.5")
            .assertTextContains("kg")
        composeRule.onNodeWithTag(trackRowTag(1)).assert(!hasText("No change"))
        composeRule.onNodeWithTag(trackRowTag(2)).assertTextContains("Body Fat").assertTextContains("No entries")
    }

    @Test
    fun `a row shows the change from the entry before with an arrow and a sign, towards or away from the goal`() {
        add(1, today.minusDays(3), 82.0)
        add(1, today.minusDays(2), 81.5)
        add(2, today.minusDays(3), 18.0)
        add(2, today.minusDays(2), 18.5)
        runBlocking {
            repository.setGoal(1, MeasurementGoal.Decrease)
            repository.setGoal(2, MeasurementGoal.Decrease)
        }
        openTrackerFromDrawer()

        composeRule
            .onNodeWithTag(trackRowTag(1))
            .assertTextContains("2 days ago")
            .assertTextContains("-0.5 kg")
            .assert(hasContentDescription("down, towards your goal"))
        composeRule
            .onNodeWithTag(trackRowTag(2))
            .assertTextContains("+0.5 %")
            .assert(hasContentDescription("up, away from your goal"))
    }

    @Test
    fun `a row without a goal has an arrow that only says up or down, and equal values say no change`() {
        add(1, today.minusDays(9), 82.0)
        add(1, today.minusDays(1), 83.0)
        add(2, today.minusDays(9), 18.0)
        add(2, today.minusDays(1), 18.0)
        openTrackerFromDrawer()

        composeRule
            .onNodeWithTag(trackRowTag(1))
            .assertTextContains("+1 kg")
            .assert(hasContentDescription("up"))
        composeRule
            .onNodeWithTag(trackRowTag(2))
            .assertTextContains("No change")
            .assert(!hasContentDescription("up") and !hasContentDescription("down"))
    }

    @Test
    fun `each state of a row, with its arrow described, as the list draws it`() {
        val kg = ShownUnit(MeasurementUnit.KILOGRAMS)
        val cm = ShownUnit(MeasurementUnit.CENTIMETRES)
        val at = LocalDateTime.of(2026, 12, 2, 7, 30)
        val latest = { value: Double -> EntryRow(1, value, at, "") }
        composeRule.setContent {
            SetsmithTheme {
                TrackTab(
                    BodyTrackerUiState(
                        isLoading = false,
                        measurements =
                            listOf(
                                TrackedMeasurementRow(
                                    1,
                                    "Body weight",
                                    kg,
                                    latest(81.4),
                                    EntryAge.Today,
                                    EntryChange(ValueDirection.DOWN, 0.5, GoalEffect.TOWARDS),
                                ),
                                TrackedMeasurementRow(
                                    2,
                                    "Waist",
                                    cm,
                                    latest(86.0),
                                    EntryAge.Weeks(2),
                                    EntryChange(ValueDirection.UP, 0.5, GoalEffect.AWAY),
                                ),
                                TrackedMeasurementRow(3, "Chest", cm, latest(104.0), EntryAge.Weeks(2), null),
                                TrackedMeasurementRow(4, "Neck", cm, null),
                            ),
                    ),
                    onMeasurementClick = {},
                )
            }
        }

        composeRule.onNodeWithTag(trackRowTag(1)).assertTextContains("today")
        composeRule.onNodeWithTag(trackRowTag(1)).assert(hasContentDescription("down, towards your goal"))
        composeRule.onNodeWithTag(trackRowTag(2)).assertTextContains("2 weeks ago")
        composeRule.onNodeWithTag(trackRowTag(2)).assert(hasContentDescription("up, away from your goal"))
        composeRule.onNodeWithTag(trackRowTag(3)).assert(!hasText("No change"))
        composeRule.onNodeWithTag(trackRowTag(4)).assertTextContains("No entries")
    }

    @Test
    fun `values and changes are shown in pounds when the unit system is imperial`() {
        runBlocking { settings.setUnitSystem(UnitSystem.IMPERIAL) }
        add(1, today.minusDays(1), 80.0)
        add(1, today, 90.718474)
        openTrackerFromDrawer()

        composeRule.onNodeWithTag(trackRowTag(1)).assertTextContains("200").assertTextContains("lb")
    }

    @Test
    fun `tapping a row opens the entry form of that measurement, which saves and returns to the list`() {
        openTrackerFromDrawer()
        composeRule.onNodeWithText("Body Weight").performClick()

        composeRule.onNodeWithText("New entry").assertIsDisplayed()
        composeRule.onNodeWithText("Save").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Value (kg)").performTextReplacement("81.5")
        composeRule.onNode(hasSetTextAction() and hasText("Comment")).performTextInput("morning weigh-in")
        composeRule.onNodeWithText("Save").performClick()

        composeRule.onNodeWithTag(trackRowTag(1)).assertTextContains("81.5").assertTextContains("today")
        val stored = runBlocking { repository.observeEntries(1).first().single() }
        assertEquals(81.5, stored.value, 0.0)
        assertEquals("morning weigh-in", stored.comment)
    }

    @Test
    fun `the manage icon of the top bar opens the measurements, and one enabled there appears in the tracker`() {
        openTrackerFromDrawer()
        composeRule.onNodeWithText("Neck").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Manage measurements").performClick()

        composeRule.onNodeWithContentDescription("Show Neck in the body tracker").performClick()
        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithText("Neck").assertIsDisplayed()
    }

    @Test
    fun `reset in the list of measurements asks for confirmation and then deletes the entries`() {
        add(1, today, 80.0)
        openTrackerFromDrawer()
        composeRule.onNodeWithContentDescription("Manage measurements").performClick()

        composeRule.onNodeWithText("Body Weight").performClick()
        composeRule.onNodeWithText("Reset").performClick()
        composeRule.onNodeWithText("Reset Body Weight?").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        assertEquals(1, runBlocking { repository.observeEntries(1).first().size })

        composeRule.onNodeWithText("Body Weight").performClick()
        composeRule.onNodeWithText("Reset").performClick()
        composeRule.onNodeWithText("Reset").performClick()

        assertEquals(0, runBlocking { repository.observeEntries(1).first().size })
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithTag(trackRowTag(1)).assertTextContains("No entries")
    }
}
