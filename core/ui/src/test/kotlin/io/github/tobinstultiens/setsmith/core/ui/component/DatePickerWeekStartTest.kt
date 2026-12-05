package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek

/** GAP-07 / #148: a Material date picker starts its week on the app's first day of the week. */
@OptIn(ExperimentalMaterial3Api::class)
@Config(qualifiers = "en-rUS-w400dp-h900dp")
@RunWith(RobolectricTestRunner::class)
class DatePickerWeekStartTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** The weekday names of the picker's header (their content descriptions), left to right. */
    private fun columns(first: DayOfWeek?): List<String> {
        composeRule.setContent {
            CompositionLocalProvider(LocalFirstDayOfWeek provides first) {
                WithAppFirstDayOfWeek { DatePicker(state = rememberDatePickerState()) }
            }
        }
        val names = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        return names
            .map { name ->
                val node = composeRule.onAllNodesWithContentDescription(name).fetchSemanticsNodes().first()
                name to node.boundsInRoot.left
            }.sortedBy { it.second }
            .map { it.first }
    }

    @Test
    fun `without an app first day the picker keeps its locale's week, Sunday first in the US`() {
        assertEquals("Sunday", columns(null).first())
    }

    @Test
    fun `a Monday-first app week puts Monday in the first column and Sunday in the last`() {
        val order = columns(DayOfWeek.MONDAY)
        assertEquals("Monday", order.first())
        assertEquals("Sunday", order.last())
    }

    @Test
    fun `a Saturday-first app week puts Saturday in the first column and Friday in the last`() {
        val order = columns(DayOfWeek.SATURDAY)
        assertEquals("Saturday", order.first())
        assertEquals("Friday", order.last())
    }
}
