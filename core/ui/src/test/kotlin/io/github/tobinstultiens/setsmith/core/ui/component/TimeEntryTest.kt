package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextReplacement
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TimeEntryTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var seconds by mutableLongStateOf(0)

    private fun setContent(showHours: Boolean = true) {
        composeRule.setContent {
            SetsmithTheme {
                TimeEntry(seconds = seconds, onSecondsChange = { seconds = it }, showHours = showHours)
            }
        }
    }

    private fun field(name: String) = composeRule.onNodeWithContentDescription(name)

    // The value is reported from a collector that runs just after the action; wait for it before reading.
    private fun reportedSeconds(): Long {
        composeRule.waitForIdle()
        return seconds
    }

    @Test
    fun `hours, minutes and seconds are reported as seconds`() {
        setContent()

        field("Hours").performTextReplacement("1")
        field("Minutes").performTextReplacement("2")
        field("Seconds").performTextReplacement("3")

        assertEquals(3723L, reportedSeconds())
    }

    @Test
    fun `the fields show the value they are given`() {
        seconds = 1500
        setContent()

        field("Hours").assertTextEquals("0")
        field("Minutes").assertTextEquals("25")
        field("Seconds").assertTextEquals("0")
    }

    @Test
    fun `seconds above 59 are carried over into the minutes`() {
        setContent()

        field("Minutes").performTextReplacement("5")
        field("Seconds").performTextReplacement("75")

        assertEquals(375L, reportedSeconds())
        field("Minutes").assertTextEquals("6")
        field("Seconds").assertTextEquals("15")
    }

    @Test
    fun `minutes above 59 are carried over into the hours`() {
        setContent()

        field("Minutes").performTextReplacement("90")

        assertEquals(5400L, reportedSeconds())
        field("Hours").assertTextEquals("1")
        field("Minutes").assertTextEquals("30")
    }

    @Test
    fun `only digits are accepted and an empty field is zero`() {
        setContent()

        field("Minutes").performTextReplacement("a1-2.")
        assertEquals(720L, reportedSeconds())

        field("Minutes").performTextReplacement("")
        assertEquals(0L, reportedSeconds())
    }

    @Test
    fun `a value changed from outside replaces the fields`() {
        setContent()

        composeRule.runOnIdle { seconds = 3723 }

        field("Hours").assertTextEquals("1")
        field("Minutes").assertTextEquals("2")
        field("Seconds").assertTextEquals("3")
    }

    @Test
    fun withoutHoursMinutesStayAsTypedAndSecondsCarryIntoThem() {
        seconds = 5430
        setContent(showHours = false)

        composeRule.onNodeWithContentDescription("Hours").assertDoesNotExist()
        field("Minutes").assertTextEquals("90")
        field("Seconds").assertTextEquals("30")

        field("Minutes").performTextReplacement("2")
        field("Seconds").performTextReplacement("75")
        assertEquals(195L, reportedSeconds())
        field("Minutes").assertTextEquals("3")
        field("Seconds").assertTextEquals("15")
    }

    @Test
    fun withoutHoursACarryPast99MinutesStopsAt99Minutes59Seconds() {
        seconds = 0
        setContent(showHours = false)

        field("Minutes").performTextReplacement("99")
        field("Seconds").performTextReplacement("60")
        assertEquals(5999L, reportedSeconds())
        field("Minutes").assertTextEquals("99")
        field("Seconds").assertTextEquals("59")
    }
}
