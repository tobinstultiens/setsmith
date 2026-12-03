package io.github.tobinstultiens.setsmith.feature.data.history

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/** The stateless delete history screen: what it says for each state, and the second step's guards. */
@Config(qualifiers = "w411dp-h891dp")
@RunWith(RobolectricTestRunner::class)
class DeleteHistoryScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val counts = HistoryCounts(sets = 4, setsWithComments = 1, emptiedDays = 2, workoutComments = 2)

    private fun dialogNode(text: String) = composeRule.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    @Test
    fun `with no choice it explains what is kept and offers no delete`() {
        composeRule.setContent { SetsmithTheme { DeleteHistoryScreen(DeleteHistoryUiState(), DeleteHistoryActions()) } }

        composeRule.onNodeWithText("Removes logged workouts in bulk. There is no undo.").assertIsDisplayed()
        composeRule.onNodeWithText("Always kept:", substring = true).performScrollTo().assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "Choose what to delete to see what will be removed.",
            ).performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Automatic backup is off.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Delete…").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `the time of the last automatic backup is shown with the rotation warning`() {
        val state =
            DeleteHistoryUiState(automaticBackup = AutomaticBackupInfo(true, Instant.parse("2026-12-01T19:45:00Z")))
        composeRule.setContent { SetsmithTheme { DeleteHistoryScreen(state, DeleteHistoryActions()) } }

        composeRule.onNodeWithText("Last automatic backup:", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Backups you save yourself are never removed.", substring = true).assertExists()
    }

    @Test
    fun `the confirmation of one exercise shows the numbers and deletes with one more tap`() {
        var confirmed = 0
        val state =
            DeleteHistoryUiState(confirmation = HistoryConfirmation(HistoryScope.OneExercise(1), counts))
        composeRule.setContent {
            SetsmithTheme { DeleteHistoryScreen(state, DeleteHistoryActions(onConfirmDelete = { confirmed++ })) }
        }

        dialogNode("Delete these workouts?").assertIsDisplayed()
        dialogNode("4 sets").assertIsDisplayed()
        dialogNode("2 days will be left without sets").assertIsDisplayed()
        dialogNode("Workout comments and workout times are kept").assertIsDisplayed()
        dialogNode("This cannot be undone.").assertIsDisplayed()
        dialogNode("Delete 4 sets").assertIsEnabled().performClick()

        assertEquals(1, confirmed)
    }

    @Test
    fun `the confirmation of all history needs the word typed before its button works`() {
        var state by mutableStateOf(DeleteHistoryUiState(confirmation = HistoryConfirmation(HistoryScope.All, counts)))
        val words = mutableListOf<String>()
        composeRule.setContent {
            SetsmithTheme {
                DeleteHistoryScreen(
                    state,
                    DeleteHistoryActions(
                        onTypedWordChange = { state = state.copy(typedWord = it) },
                        onConfirmDelete = { words += it },
                    ),
                )
            }
        }

        dialogNode("Delete all workout history?").assertIsDisplayed()
        dialogNode("Type DELETE to confirm.").assertIsDisplayed()
        dialogNode("2 workout comments").assertIsDisplayed()
        dialogNode("Delete 4 sets").assertIsNotEnabled()

        dialogNode("Confirmation word").performTextInput("DELETE")

        dialogNode("Delete 4 sets").assertIsEnabled().performClick()
        assertEquals(listOf("DELETE"), words)
    }

    @Test
    fun `a restored typed word is shown in the field again`() {
        val state =
            DeleteHistoryUiState(
                confirmation = HistoryConfirmation(HistoryScope.All, counts),
                typedWord = "DELETE",
            )
        composeRule.setContent { SetsmithTheme { DeleteHistoryScreen(state, DeleteHistoryActions()) } }

        dialogNode("DELETE").assertExists()
        dialogNode("Delete 4 sets").assertIsEnabled()
    }
}
