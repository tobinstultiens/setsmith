package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.height
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryAge
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryChange
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryContext
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEffect
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeMeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalDateTime

/** The entry form of the body tracker: its layout, Save and Clear, Update and Delete (UI-10). */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class EntryEditorScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 2)
    private val repository = FakeMeasurementRepository()
    private val settings = FakeSettingsRepository()
    private val clock = fixedClock("2026-12-02T07:30:00Z")
    private val viewModels = FakeBodyTrackerViewModels(repository, settings, clock)

    private fun add(
        date: LocalDate,
        value: Double,
        comment: String = "",
    ) = runBlocking {
        repository.saveEntry(
            MeasurementEntry(measurementId = 1, dateTime = date.atTime(7, 30), value = value, comment = comment),
        )
    }

    private fun entries() = runBlocking { repository.observeEntries(1).first() }

    private fun formState(context: EntryContext?) =
        EntryEditorUiState(
            isLoading = false,
            isNew = true,
            measurementName = "Body Weight",
            unit = ShownUnit(MeasurementUnit.KILOGRAMS),
            value = 81.5,
            dateTime = LocalDateTime.of(2026, 12, 2, 7, 30),
            canSave = true,
            context = context,
        )

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w360dp-h640dp")
    @Test
    fun `at 360 dp and font scale 1_3 the date and the time each stay on one line`() {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                SetsmithTheme {
                    EntryEditorScreen(formState(null), EntryEditorActions({}, {}, {}, {}, {}, {}, {}, {}))
                }
            }
        }

        val date = composeRule.onNode(hasText("Dec 2, 2026")).getUnclippedBoundsInRoot()
        val time = composeRule.onNode(hasText("7:30", substring = true)).getUnclippedBoundsInRoot()
        assertEquals("the time is not broken over two lines", date.height.value, time.height.value, 1f)
    }

    @Test
    fun `the form keeps its layout when the Last line appears, disappears or gets a change`() {
        val last = EntryContext(82.0, EntryAge.Days(3), null)
        val withChange = last.copy(change = EntryChange(ValueDirection.DOWN, 0.5, GoalEffect.TOWARDS))
        var context by mutableStateOf<EntryContext?>(null)
        composeRule.setContent {
            SetsmithTheme {
                EntryEditorScreen(formState(context), EntryEditorActions({}, {}, {}, {}, {}, {}, {}, {}))
            }
        }

        fun tops() =
            listOf("Save", "Clear", "Comment").map {
                composeRule.onNodeWithText(it).getUnclippedBoundsInRoot().top
            } + composeRule.onNodeWithTag(BODY_ENTRY_CONTEXT_SLOT_TAG).getUnclippedBoundsInRoot().height

        val without = tops()
        context = last
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(BODY_ENTRY_CONTEXT_TAG).assertIsDisplayed()
        val withLast = tops()
        context = withChange
        composeRule.waitForIdle()
        val withLastAndChange = tops()

        assertEquals(without, withLast)
        assertEquals(without, withLastAndChange)
    }

    @Test
    fun `a new entry has Save and Clear, and Save needs a value`() {
        composeRule.openBodyTrackerFromHomeMenu(viewModels, settings, clock)
        composeRule.onNodeWithText("Body Weight").performClick()

        composeRule.onNodeWithText("Save").assertIsNotEnabled()
        composeRule.onNodeWithText("Clear").assertIsEnabled()
        composeRule.onNodeWithText("Update").assertDoesNotExist()
        composeRule.onNodeWithText("Delete").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Value (kg)").performTextReplacement("80")
        composeRule.onNodeWithText("Save").assertIsEnabled()
    }

    @Test
    fun `Clear empties the value and the comment`() {
        add(today.minusDays(1), 82.0)
        composeRule.openBodyTrackerFromHomeMenu(viewModels, settings, clock)
        composeRule.onNodeWithText("Body Weight").performClick()
        // The form starts at the latest value.
        composeRule.onNodeWithContentDescription("Value (kg)").assert(hasText("82"))
        composeRule.onNode(hasSetTextAction() and hasText("Comment")).performTextInput("after a run")

        composeRule.onNodeWithText("Clear").performClick()

        composeRule.onNodeWithContentDescription("Value (kg)").assert(hasText("0"))
        composeRule.onNode(hasSetTextAction() and hasText("Comment")).assert(hasText("Comment"))
        composeRule.onNodeWithText("Save").assertIsNotEnabled()
        assertEquals(1, entries().size)
    }

    @Test
    fun `an entry is changed with Update and removed with Delete after a confirmation`() {
        add(today.minusDays(1), 82.0, "before")
        composeRule.openBodyTrackerFromHomeMenu(viewModels, settings, clock)
        composeRule.onNodeWithText("History").performClick()
        composeRule.onNodeWithText("82 kg").performClick()

        composeRule.onNodeWithText("Edit entry").assertIsDisplayed()
        composeRule.onNodeWithText("Save").assertDoesNotExist()
        composeRule.onNodeWithText("Clear").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Value (kg)").performTextReplacement("81")
        composeRule.onNodeWithText("Update").performClick()

        assertEquals(81.0, entries().single().value, 0.0)
        assertEquals("before", entries().single().comment)

        composeRule.onNodeWithText("81 kg").performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("Delete this entry?").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        assertEquals(1, entries().size)

        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNode(hasText("Delete") and hasAnyAncestor(isDialog())).performClick()

        assertEquals(0, entries().size)
        composeRule.onNodeWithText("No entries.").assertIsDisplayed()
    }
}
