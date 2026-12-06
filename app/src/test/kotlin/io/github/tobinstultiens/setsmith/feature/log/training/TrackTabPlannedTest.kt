package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Planned sets on the Track tab of a 360 x 640 dp screen (EFF-06, board `Main.dc.html`): planned rows numbered in their
 * place and read as "planned", the foot line under the rows, the buttons while the form stands on the next planned set
 * by itself (Save, Drop, Clear) and with a planned row tapped (Save, Drop off, Delete), and the count of the "Exercises"
 * panel with the planned sets beside it.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class TrackTabPlannedTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val calls = TrackCalls()
    private val foot = "Grey rows are planned by the routine. They count once you save them."

    /** Set 1 done; sets 2 and 3 planned. */
    private val sets: List<WorkoutSet> = benchSets(3) { index, set -> set.copy(isPlanned = index > 0) }

    private fun show(state: TrainingUiState) {
        composeRule.setContent { SetsmithTheme { TrackTabScreen(state, calls) } }
    }

    private fun button(text: String) = composeRule.onNode(hasText(text) and hasClickAction())

    private fun standing(selected: Long? = null) =
        trackState(
            ExerciseType.WEIGHT_AND_REPS,
            sets,
            selectedSetId = selected,
            drop = DropUi(isAvailable = true, canDrop = selected == null),
        ).copy(standingSetId = 2)

    @Test
    fun `planned rows are numbered in their place, read as planned, and the foot line is under the rows`() {
        show(standing())

        composeRule.onNodeWithContentDescription("1, 57.5 kg, 9 reps", substring = true).assertIsDisplayed()
        val second = composeRule.onNodeWithContentDescription("2, planned, 60 kg, 8 reps", substring = true)
        val third = composeRule.onNodeWithContentDescription("3, planned, 62.5 kg, 7 reps", substring = true)
        second.assertIsDisplayed()
        third.assertIsDisplayed()
        val footBounds = composeRule.onNodeWithText(foot).assertIsDisplayed().getBoundsInRoot()
        assertTrue("the foot is under the last row", footBounds.top >= third.getBoundsInRoot().bottom - 1.dp)
    }

    @Test
    fun `the row the form stands on by itself is not marked as selected, a row chosen by hand is`() {
        show(standing())
        composeRule.onNode(hasContentDescription("2, planned", substring = true)).assertIsNotSelected()
    }

    @Test
    fun `standing on the next planned set the buttons are Save, Drop and Clear`() {
        show(standing())

        button("Save").assertIsEnabled().performClick()
        button("Drop").assertIsEnabled()
        button("Clear").assertIsEnabled()
        composeRule.onNodeWithText("Update").assertDoesNotExist()
        composeRule.onNodeWithText("Delete").assertDoesNotExist()
        assertEquals(listOf("save"), calls.saves)
    }

    @Test
    fun `a planned row tapped gives Save, Drop off and Delete`() {
        show(standing(selected = 3))

        composeRule.onNode(hasContentDescription("3, planned", substring = true)).assertIsSelected()
        button("Save").assertIsEnabled().performClick()
        button("Drop").assertIsNotEnabled()
        button("Delete").assertIsEnabled().performClick()
        composeRule.onNodeWithText("Update").assertDoesNotExist()
        composeRule.onNodeWithText("Clear").assertDoesNotExist()
        assertEquals(listOf("save", "delete"), calls.saves)
    }

    @Test
    fun `without planned sets there is no foot line`() {
        show(trackState(ExerciseType.WEIGHT_AND_REPS, benchSets(3)))

        composeRule.onNodeWithText(foot).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("planned", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the Exercises panel counts done sets with the planned ones beside them`() {
        show(
            standing().copy(
                dayExercises =
                    listOf(
                        DayExerciseUi(1, "Bench Press", CompletionProgress(1, 1, planned = 2), isCurrent = true),
                        DayExerciseUi(2, "Squat", CompletionProgress(0, 0, planned = 3), isCurrent = false),
                        DayExerciseUi(3, "Row", CompletionProgress(0, 2), isCurrent = false),
                    ),
            ),
        )

        composeRule.onNode(isTitleButton).performClick()

        composeRule.onNodeWithText("1 set, 2 planned").assertIsDisplayed()
        composeRule.onNodeWithText("0 sets, 3 planned").assertIsDisplayed()
        composeRule.onNodeWithText("2 sets").assertIsDisplayed()
    }
}
