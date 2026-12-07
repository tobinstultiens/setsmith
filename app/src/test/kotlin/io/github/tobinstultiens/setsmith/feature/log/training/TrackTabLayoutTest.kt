package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The input area of the Track tab on a 360 x 640 dp screen (UI-04): which steppers each of the ten exercise types
 * shows and in which order, the primary action row under them, and that all of it is visible without scrolling.
 */
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class TrackTabLayoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var type by mutableStateOf(ExerciseType.WEIGHT_AND_REPS)
    private var selected by mutableStateOf<Long?>(null)
    private val calls = TrackCalls()

    private fun show() {
        composeRule.setContent {
            SetsmithTheme { TrackTabScreen(trackState(type, benchSets(4), selected), calls) }
        }
    }

    private fun bounds(node: SemanticsNodeInteraction): DpRect = node.getBoundsInRoot()

    private fun label(text: String) = composeRule.onNodeWithText(text)

    private fun field(description: String) = composeRule.onNodeWithContentDescription(description)

    /** The labels of the steppers and the time entry, in the order the type must show them. */
    private fun expectedLabels(type: ExerciseType) =
        listOfNotNull(
            "Weight (kg)".takeIf { type.hasWeight },
            "Reps".takeIf { type.hasReps },
            "Distance".takeIf { type.hasDistance },
            "Time".takeIf { type.hasTime },
        )

    private val allLabels = listOf("Weight (kg)", "Reps", "Distance", "Time")

    @Test
    fun `every type shows label, minus, value and plus in the order weight, reps, distance, time`() {
        show()
        for (current in ExerciseType.entries) {
            composeRule.runOnIdle { type = current }
            composeRule.waitForIdle()
            val expected = expectedLabels(current)
            val centre = bounds(composeRule.onRoot()).width / 2

            for (name in allLabels - expected.toSet()) label(name).assertDoesNotExist()
            val tops = expected.map { bounds(label(it)).top }
            assertEquals("$current: order of the inputs", tops.sorted(), tops)

            for (name in expected) {
                val text = bounds(label(name))
                if (name == "Time") {
                    // The time entry sits where a stepper would, without minus and plus.
                    val hours = bounds(field("Hours"))
                    val seconds = bounds(field("Seconds"))
                    assertTrue("$current: time below its label", hours.top >= text.bottom)
                    assertTrue("$current: time entry in one row", hours.top == seconds.top)
                    field("Decrease Time").assertDoesNotExist()
                    continue
                }
                val value = bounds(field(name))
                val minus = bounds(field("Decrease $name"))
                val plus = bounds(field("Increase $name"))
                assertTrue("$current $name: value below its label", value.top >= text.bottom)
                assertTrue("$current $name: minus, value, plus left to right", minus.right <= value.left)
                assertTrue("$current $name: plus after the value", value.right <= plus.left)
                assertEquals(
                    "$current $name: minus and plus on the value's row",
                    (value.top + value.bottom).value,
                    (minus.top + minus.bottom).value,
                    1f,
                )
                assertEquals("$current $name: stepper centred", centre.value, (minus.left + plus.right).value / 2, 1f)
            }
        }
    }

    @Test
    fun `a distance has its unit choice under the stepper and a time-only exercise has no stepper`() {
        show()
        composeRule.runOnIdle { type = ExerciseType.DISTANCE_AND_TIME }
        composeRule.waitForIdle()
        val distance = bounds(field("Distance"))
        assertTrue(bounds(composeRule.onNodeWithText("km")).top >= distance.bottom)
        assertTrue(bounds(composeRule.onNodeWithText("km")).bottom <= bounds(label("Time")).top)

        composeRule.runOnIdle { type = ExerciseType.TIME }
        composeRule.waitForIdle()
        field("Decrease Time").assertDoesNotExist()
        field("Minutes").assertExists()
    }

    @Test
    fun `save and clear fill the row directly under the inputs, with Drop between for weight`() {
        show()
        for (current in ExerciseType.entries) {
            composeRule.runOnIdle { type = current }
            composeRule.waitForIdle()
            val save = bounds(composeRule.onNodeWithText("Save"))
            val clear = bounds(composeRule.onNodeWithText("Clear"))
            val lowestInput = lowestInput(current)
            // EFF-07: effort is a chip on a label line, no longer a row between the inputs and the buttons.
            field("Effort, 6 to 10").assertDoesNotExist()
            composeRule.onNode(hasContentDescription("Effort, not set") and hasClickAction()).assertExists()

            if (current.hasWeight) {
                // EFF-03: Save, Drop, Clear; Save twice as wide as each of the others.
                val drop = bounds(composeRule.onNodeWithText("Drop"))
                assertEquals("$current: Drop between", true, save.right <= drop.left && drop.right <= clear.left)
                assertEquals("$current: Drop as wide as Clear", drop.width.value, clear.width.value, 1f)
                assertTrue("$current: Save twice as wide", save.width >= clear.width * 1.8f)
            } else {
                composeRule.onNodeWithText("Drop").assertDoesNotExist()
                assertEquals("$current: equal widths", save.width.value, clear.width.value, 1f)
            }
            assertTrue("$current: at least 48 dp high", save.height >= 48.dp && clear.height >= 48.dp)
            assertEquals("$current: one row", save.top, clear.top)
            assertTrue("$current: full width", (save.left + (360.dp - clear.right)).value <= 33f)
            assertTrue("$current: buttons under the inputs", save.top >= lowestInput)
            assertTrue("$current: buttons directly under the inputs", save.top - lowestInput <= 24.dp)
        }
    }

    @Test
    fun `with Track effort off the buttons are directly under the inputs`() {
        composeRule.setContent {
            SetsmithTheme { TrackTabScreen(trackState(type, benchSets(4), selected, showEffort = false), calls) }
        }
        for (current in ExerciseType.entries) {
            composeRule.runOnIdle { type = current }
            composeRule.waitForIdle()
            val save = bounds(composeRule.onNodeWithText("Save"))
            val lowestInput = lowestInput(current)

            field("Effort, not set").assertDoesNotExist()
            assertTrue("$current: under the inputs", save.top >= lowestInput)
            assertTrue("$current: directly under the inputs", save.top - lowestInput <= 24.dp)
        }
    }

    @Test
    fun `while a set is selected the buttons are update and delete, and each acts`() {
        selected = 2
        show()
        composeRule.onNodeWithText("Save").assertDoesNotExist()
        composeRule.onNodeWithText("Clear").assertDoesNotExist()
        val update = bounds(composeRule.onNodeWithText("Update"))
        val delete = bounds(composeRule.onNodeWithText("Delete"))
        // EFF-03: Drop sits between them for a weight exercise; Update is twice as wide as each of the others.
        val drop = bounds(composeRule.onNodeWithText("Drop"))
        assertEquals(drop.width.value, delete.width.value, 1f)
        assertTrue(update.width >= delete.width * 1.8f)
        assertEquals(update.top, delete.top)
        assertEquals(update.top, drop.top)

        composeRule.onNodeWithText("Update").performClick()
        composeRule.onNodeWithText("Delete").performClick()
        assertEquals(listOf("update", "delete"), calls.saves)
    }

    @Test
    fun `the inputs and the action row are fully visible without scrolling for every type, with numbers`() {
        show()
        val screen = bounds(composeRule.onRoot()).height
        val report = StringBuilder()
        for (current in ExerciseType.entries) {
            for (isSelected in listOf(null, 2L)) {
                composeRule.runOnIdle {
                    type = current
                    selected = isSelected
                }
                composeRule.waitForIdle()
                val action = composeRule.onNodeWithText(if (isSelected == null) "Save" else "Update")
                val bottom = bounds(action).bottom
                val top = bounds(label(expectedLabels(current).first())).top
                report.append(
                    "$current ${if (isSelected == null) "add" else "edit"}: inputs from $top to $bottom of $screen\n",
                )
                assertTrue(
                    "$current: action row ends at $bottom, below the screen ($screen)\n$report",
                    bottom <= screen,
                )
                assertTrue("$current: inputs start at $top, above the screen", top >= 0.dp)
            }
        }
        println(report)
    }

    @Test
    fun `at 640 dp the input area leaves room for a status bar, a navigation bar and a set row`() {
        show()
        val screen = bounds(composeRule.onRoot()).height
        var worst = 0.dp
        for (current in ExerciseType.entries) {
            composeRule.runOnIdle { type = current }
            composeRule.waitForIdle()
            worst = maxOf(worst, bounds(composeRule.onNodeWithText("Save")).bottom)
        }
        // The system bars take about 24 + 48 dp of the 640 and one set row needs 48 dp more.
        assertTrue("the lowest Save button ends at $worst of $screen", worst + 72.dp + 48.dp <= screen)
    }

    private fun lowestInput(current: ExerciseType): Dp {
        val names =
            expectedLabels(current).flatMap { name ->
                if (name ==
                    "Time"
                ) {
                    listOf("Hours", "Minutes", "Seconds")
                } else {
                    listOf(name, "Decrease $name", "Increase $name")
                }
            } + listOfNotNull("km".takeIf { current.hasDistance })
        return names.maxOf { name ->
            val node = if (name == "km") composeRule.onNodeWithText(name) else field(name)
            bounds(node).bottom
        }
    }
}
