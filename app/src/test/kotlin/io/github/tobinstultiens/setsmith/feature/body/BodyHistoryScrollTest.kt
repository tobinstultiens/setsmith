package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** The History list shows an entry that becomes the newest without scrolling by hand (issue 92). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h640dp")
class BodyHistoryScrollTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val start = LocalDate.of(2026, 12, 1)
    private val unit = ShownUnit(MeasurementUnit.KILOGRAMS)

    /** One entry per day; the entry id is also its comment, so a row can be found by its text. */
    private fun state(days: List<Long>) =
        BodyHistoryUiState(
            isLoading = false,
            filters = listOf(HistoryFilterOption(1, "Body Weight", true)),
            days =
                days.sortedDescending().map { day ->
                    val at = start.plusDays(day).atTime(7, 30)
                    HistoryDay(
                        at.toLocalDate(),
                        listOf(HistoryRow(day + 100, 1, "Body Weight", unit, 80.0, at, "entry $day", null)),
                    )
                },
        )

    private val forty = (1L..40L).toList()
    private var shown by mutableStateOf(state(forty))

    private fun show() =
        composeRule.setContent {
            SetsmithTheme { BodyHistoryScreen(state = shown, actions = BodyHistoryActions()) }
        }

    private fun scrollDown() {
        composeRule.onNodeWithTag(BODY_HISTORY_LIST_TAG).performScrollToIndex(60)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("entry 40").assertDoesNotExist()
    }

    @Test
    fun `an entry that becomes the newest is shown at the top of a list scrolled down`() {
        show()
        scrollDown()

        shown = state(forty + 41L)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("entry 41").assertIsDisplayed()
    }

    @Test
    fun `an older entry does not move the list`() {
        show()
        scrollDown()

        shown = state(forty + -1L)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("entry 40").assertDoesNotExist()
        composeRule.onNodeWithText("entry 10").assertIsDisplayed()
    }

    @Test
    fun `the first showing keeps the list at its top`() {
        show()
        composeRule.onNodeWithText("entry 40").assertIsDisplayed()
    }
}
