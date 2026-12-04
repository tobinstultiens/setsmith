package io.github.tobinstultiens.setsmith.feature.progress.records

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.tobinstultiens.setsmith.core.domain.calc.ActualRecord
import io.github.tobinstultiens.setsmith.core.domain.calc.EstimatedRecord
import io.github.tobinstultiens.setsmith.core.domain.calc.EstimatedRecords
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** The records tab on its own at 360 dp: its two views, the kept choice, the row's weight, unit and date. */
@Config(qualifiers = "w360dp-h800dp")
@RunWith(RobolectricTestRunner::class)
class RecordsTabTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val set = WorkoutSet(id = 1, exerciseId = 1, date = LocalDate.of(2026, 11, 2), weightKg = 82.5, reps = 4)
    private val state =
        RecordsUiState(
            isLoading = false,
            unitSystem = UnitSystem.METRIC,
            actual =
                listOf(
                    ActualRecord(3, set.copy(reps = 3, weightKg = 80.0), isFaded = true),
                    ActualRecord(4, set, isFaded = false),
                ),
            estimated = EstimatedRecords(98.19, set, listOf(EstimatedRecord(1, 98.19), EstimatedRecord(2, 92.0))),
        )
    private val clicked = mutableListOf<Int>()

    @Composable
    private fun content() {
        SetsmithTheme {
            RecordsTab(
                state = state,
                rangeOpen = false,
                onRangeDismiss = {},
                onStartChange = {},
                onEndChange = {},
                onRecordClick = { clicked += it },
            )
        }
    }

    @Test
    fun `a row shows the rep count, the weight with its unit, the date and a tap reports its reps`() {
        composeRule.setContent { content() }

        composeRule.onNodeWithText("4 reps").assertIsDisplayed()
        composeRule.onNode(hasText("82.5 kg")).assertIsDisplayed()
        composeRule.onAllNodesWithText("Nov 2, 2026", useUnmergedTree = true).assertCountEquals(2)
        composeRule.onNodeWithTag(actualRecordTag(4)).performClick()
        composeRule.onNodeWithTag(actualRecordTag(3)).performClick()
        assertEquals(listOf(4, 3), clicked)
    }

    @Test
    fun `Actual and Estimated are a segmented choice, and the chosen one survives a rotation`() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { content() }
        composeRule.onNodeWithText("Actual").assertIsDisplayed()
        composeRule.onNodeWithText("Best estimated 1RM", substring = true).assertDoesNotExist()

        composeRule.onNodeWithText("Estimated").performClick()
        composeRule.onNodeWithText("Best estimated 1RM", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("98.19", substring = true).assertIsDisplayed()

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("Best estimated 1RM", substring = true).assertIsDisplayed()
        composeRule.onNode(hasText("Estimated")).assertIsSelected()
    }
}
