package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryContents
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseContents
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The delete confirmations of an exercise and of a category name the goals (PRG-07) that are deleted with them, and
 * say nothing about goals when there are none.
 */
@RunWith(RobolectricTestRunner::class)
class DeleteConfirmationGoalsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun showExercise(contents: ExerciseContents) {
        composeRule.setContent {
            SetsmithTheme {
                DeleteConfirmation(
                    "Barbell Squat",
                    PendingExerciseDeletion(contents, false),
                    previewActions,
                )
            }
        }
    }

    private fun showCategory(contents: CategoryContents) {
        composeRule.setContent {
            SetsmithTheme {
                CategoryEditorScreen(
                    state =
                        CategoryEditorUiState(
                            isLoading = false,
                            isNew = false,
                            storedName = "Legs",
                            name = "Legs",
                            color = CategoryRules.palette[0],
                            deletion = PendingDeletion(contents, countsChanged = false),
                        ),
                    actions = CategoryEditorActions({}, {}, {}, {}, {}, {}, {}),
                )
            }
        }
    }

    private fun goalTexts() = composeRule.onAllNodes(hasText("goal", substring = true, ignoreCase = true))

    @Test
    fun `an exercise with goals says how many are deleted with it`() {
        showExercise(ExerciseContents(setCount = 12, routineCount = 0, goalCount = 2))
        composeRule.onNodeWithText("Delete Barbell Squat?").assertIsDisplayed()
        composeRule.onNodeWithText("2 goals of this exercise are deleted too.", substring = true).assertIsDisplayed()
    }

    @Test
    fun `an exercise with one goal uses the singular`() {
        showExercise(ExerciseContents(setCount = 1, routineCount = 2, goalCount = 1))
        composeRule.onNodeWithText("1 goal of this exercise is deleted too.", substring = true).assertIsDisplayed()
        // The routines sentence stays, ahead of the goals.
        composeRule.onNodeWithText("It is also removed from 2 routines.", substring = true).assertIsDisplayed()
    }

    @Test
    fun `an exercise without goals says nothing about goals`() {
        showExercise(ExerciseContents(setCount = 12, routineCount = 1, goalCount = 0))
        composeRule.onNodeWithText("Delete Barbell Squat?").assertIsDisplayed()
        assertEquals(0, goalTexts().fetchSemanticsNodes().size)
    }

    @Test
    fun `a category with goals says how many of its exercises are deleted with it`() {
        showCategory(CategoryContents(exerciseCount = 3, setCount = 20, goalCount = 4))
        composeRule.onNodeWithText("Delete Legs?").assertIsDisplayed()
        composeRule.onNodeWithText("4 goals of its exercises are deleted too.", substring = true).assertIsDisplayed()
    }

    @Test
    fun `a category with one goal uses the singular`() {
        showCategory(CategoryContents(exerciseCount = 1, setCount = 0, goalCount = 1))
        composeRule.onNodeWithText("1 goal of its exercises is deleted too.", substring = true).assertIsDisplayed()
    }

    @Test
    fun `a category without goals says nothing about goals`() {
        showCategory(CategoryContents(exerciseCount = 3, setCount = 20, goalCount = 0))
        composeRule.onNodeWithText("Delete Legs?").assertIsDisplayed()
        assertEquals(0, goalTexts().fetchSemanticsNodes().size)
    }
}
