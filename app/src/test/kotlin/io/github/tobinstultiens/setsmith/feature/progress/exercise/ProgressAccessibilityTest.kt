package io.github.tobinstultiens.setsmith.feature.progress.exercise

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import io.github.tobinstultiens.setsmith.core.ui.component.TopBarAction
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.progress.records.RecordsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What TalkBack finds on the progress screen's bar (issue 147): the title and category as one stop, the range button. */
@RunWith(RobolectricTestRunner::class)
class ProgressAccessibilityTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val state =
        ProgressUiState(
            isLoading = false,
            exerciseName = "Barbell Bench Press",
            categoryName = "Chest",
            tabs = ProgressTab.entries,
            selected = ProgressTab.RECORDS,
        )

    @Test
    fun `the exercise name and its category are one node, Barbell Bench Press then Chest`() {
        composeRule.setContent {
            SetsmithTheme {
                ProgressScreen(state, onBackClick = {}, onTabClick = {}, barAction = null) {}
            }
        }

        composeRule.onAllNodesWithText("Chest").assertCountEquals(1)
        composeRule.onAllNodesWithText("Barbell Bench Press").assertCountEquals(1)
        val texts =
            composeRule
                .onNodeWithText("Chest")
                .fetchSemanticsNode()
                .config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .map { it.text }
        assertEquals(listOf("Barbell Bench Press", "Chest"), texts)
        composeRule.onAllNodesWithContentDescription("Barbell Bench Press, Chest").assertCountEquals(1)
    }

    @Test
    fun `the date range button has its own icon, not the calendar's, and keeps its name`() {
        var action: TopBarAction? = null
        composeRule.setContent {
            SetsmithTheme {
                val built = rangeAction(RecordsUiState(isLoading = false)) {}
                action = built
                ProgressScreen(state, onBackClick = {}, onTabClick = {}, barAction = built) {}
            }
        }

        assertEquals(SetsmithIcons.DateRange, action?.icon)
        assertNotEquals(SetsmithIcons.Calendar, action?.icon)
        composeRule.onNodeWithContentDescription("Date range: all time").assertExists()
    }
}
