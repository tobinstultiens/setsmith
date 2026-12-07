package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import io.github.tobinstultiens.setsmith.core.domain.calc.SetColumns
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.format.RangeFormats
import io.github.tobinstultiens.setsmith.core.ui.format.SetColumnFormatter
import io.github.tobinstultiens.setsmith.core.ui.format.SetValueFormat
import io.github.tobinstultiens.setsmith.core.ui.format.UnitLabels
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.util.Locale

/**
 * The accessibility labels found by the tree walk of the Track tab and the Records tab (issue 147), read from the
 * semantics tree: the comment button's name, the record said once, the stepper label that is no stop of its own, the
 * title and subtitle of the top bar as one stop, and the plural of the reps unit.
 */
@RunWith(RobolectricTestRunner::class)
class AccessibilityLabelsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val formatter =
        SetColumnFormatter(
            SetValueFormat(
                UnitSystem.METRIC,
                Locale.US,
                UnitLabels("kg", "lb", "m", "km", "mi", "ft", reps = "reps", rep = "rep"),
            ),
            blank = "–",
            ranges = RangeFormats("%1\$d–%2\$d", "%1\$d to %2\$d"),
        )

    private fun set(reps: Int = 8) =
        WorkoutSet(
            exerciseId = 1,
            date = LocalDate.of(2026, 12, 4),
            weightKg = 62.5,
            reps = reps,
            distanceMetres = 0.0,
            distanceUnit = DistanceUnit.KILOMETRES,
            durationSeconds = 0,
        )

    @Composable
    private fun Row(
        number: Int? = 2,
        reps: Int = 8,
        comment: String? = null,
        isDrop: Boolean = false,
        isPersonalRecord: Boolean = false,
        withRecordAction: Boolean = false,
        withCommentAction: Boolean = true,
    ) {
        val type = ExerciseType.WEIGHT_AND_REPS
        SetsmithTheme {
            SetColumnsRow(
                texts = formatter.format(SetColumns.of(set(reps), type)),
                widths = SetColumnWidths.of(SetColumns.kindsOf(type)),
                number = number,
                comment = comment,
                isDrop = isDrop,
                isPersonalRecord = isPersonalRecord,
                onClick = {},
                onCommentClick = if (withCommentAction) ({}) else null,
                onRecordClick = if (withRecordAction) ({}) else null,
                recordClickLabel = "Record history for $reps reps",
            )
        }
    }

    private fun description(node: SemanticsNodeInteraction): List<String> =
        node
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.ContentDescription)
            .orEmpty()

    @Test
    fun `the comment button names its set, and a drop its set`() {
        composeRule.setContent { Row(number = 2) }
        composeRule.onNodeWithContentDescription("Add comment to set 2").assertHasClickAction()
    }

    @Test
    fun `a set with a comment is Edit comment of set 2`() {
        composeRule.setContent { Row(number = 2, comment = "Felt heavy") }
        composeRule.onNodeWithContentDescription("Edit comment of set 2").assertHasClickAction()
    }

    @Test
    fun `the comment button of a drop is named after the drop of its set`() {
        composeRule.setContent {
            Column {
                Row(number = 2, isDrop = true)
                Row(number = 3, isDrop = true, comment = "Slow")
            }
        }
        composeRule.onNodeWithContentDescription("Add comment to drop of set 2").assertHasClickAction()
        composeRule.onNodeWithContentDescription("Edit comment of drop of set 3").assertHasClickAction()
    }

    @Test
    fun `a row without a number keeps the plain names`() {
        composeRule.setContent { Row(number = null) }
        composeRule.onNodeWithContentDescription("Add comment").assertHasClickAction()
    }

    @Test
    fun `Personal record is said once by a record row, and its control stays reachable and says what it opens`() {
        composeRule.setContent { Row(isPersonalRecord = true, withRecordAction = true) }

        composeRule.onAllNodesWithContentDescription("Personal record", substring = true).assertCountEquals(1)
        composeRule
            .onAllNodesWithContentDescription("Personal record", substring = true, useUnmergedTree = true)
            .assertCountEquals(1)
        composeRule.onNodeWithContentDescription("Record history for 8 reps").assertHasClickAction()
        val row = composeRule.onNodeWithContentDescription("Personal record", substring = true)
        assertTrue(description(row).single().endsWith("Personal record"))
    }

    @Test
    fun `a stepper's visible label is hidden from TalkBack while the field keeps its description`() {
        composeRule.setContent {
            SetsmithTheme {
                LargeNumberStepper(value = 80.0, onValueChange = {}, increment = 2.5, label = "Weight (kg)")
            }
        }

        val label = composeRule.onNodeWithText("Weight (kg)").fetchSemanticsNode().config
        assertTrue(label.contains(SemanticsProperties.HideFromAccessibility))
        composeRule.onNodeWithContentDescription("Weight (kg)").assertExists()
    }

    @Test
    fun `the label of a stepper with a note and a chip is hidden, the note and the chip are not`() {
        composeRule.setContent {
            SetsmithTheme {
                LargeNumberStepper(
                    value = 80.0,
                    onValueChange = {},
                    increment = 2.5,
                    label = "Weight (kg)",
                    note = "from 60 kg",
                    chip = LabelChip("Try 62.5 kg", "Use 62.5 kg") {},
                )
            }
        }

        assertTrue(
            composeRule
                .onNodeWithText("Weight (kg)")
                .fetchSemanticsNode()
                .config
                .contains(SemanticsProperties.HideFromAccessibility),
        )
        assertFalse(
            composeRule
                .onNodeWithText("from 60 kg")
                .fetchSemanticsNode()
                .config
                .contains(SemanticsProperties.HideFromAccessibility),
        )
        composeRule.onNodeWithContentDescription("Use 62.5 kg").assertHasClickAction()
    }

    @Test
    fun `the label of a range stepper is hidden and its two fields keep their own names`() {
        composeRule.setContent {
            SetsmithTheme {
                LargeRangeStepper(
                    from = RangeStepperValue(8, "Fewest reps", {}, {}),
                    to = RangeStepperValue(12, "Most reps", {}, {}),
                    label = "Reps",
                    toWord = "to",
                    blankText = "–",
                )
            }
        }

        assertTrue(
            composeRule
                .onNodeWithText("Reps")
                .fetchSemanticsNode()
                .config
                .contains(SemanticsProperties.HideFromAccessibility),
        )
        composeRule.onNodeWithContentDescription("Fewest reps").assertExists()
        composeRule.onNodeWithContentDescription("Most reps").assertExists()
    }

    @Test
    fun `the label of a time entry stays a heading, as its fields do not carry it`() {
        composeRule.setContent {
            SetsmithTheme { LargeTimeEntry(seconds = 90, onSecondsChange = {}, label = "Time") }
        }

        val label = composeRule.onNodeWithText("Time").fetchSemanticsNode().config
        assertFalse(label.contains(SemanticsProperties.HideFromAccessibility))
        assertTrue(label.contains(SemanticsProperties.Heading))
    }

    @Test
    fun `a top bar with a subtitle is one stop, the title and the subtitle`() {
        composeRule.setContent {
            SetsmithTheme {
                OneLineTopBar(
                    title = "Barbell Bench Press",
                    modifier = Modifier.testTag("bar"),
                    subtitle = { Text("Chest") },
                    subtitleDescription = "Chest",
                )
            }
        }

        composeRule.onAllNodesWithText("Chest").assertCountEquals(1)
        composeRule.onNodeWithText("Chest").assertTextEquals("Barbell Bench Press", "Chest")
        composeRule.onAllNodesWithText("Barbell Bench Press").assertCountEquals(1)
        composeRule.onAllNodesWithContentDescription("Barbell Bench Press, Chest").assertCountEquals(1)
    }

    @Test
    fun `a set of one rep is spoken and shown as 1 rep, other counts as reps`() {
        composeRule.setContent {
            Column {
                Row(number = 1, reps = 1)
                Row(number = 2, reps = 2)
            }
        }

        composeRule.onAllNodesWithText("rep", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onAllNodesWithText("reps", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onNodeWithContentDescription("1, 62.5 kg, 1 rep").assertExists()
        composeRule.onNodeWithContentDescription("2, 62.5 kg, 2 reps").assertExists()
    }

    @Test
    fun `the date range icon is not the calendar icon`() {
        assertTrue(SetsmithIcons.DateRange != SetsmithIcons.Calendar)
        assertEquals("DateRange", SetsmithIcons.DateRange.name)
    }
}
