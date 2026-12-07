package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.domain.calc.PlanSummary
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.shared.ExercisePlanUi
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The plan lines of the routine's day view at 360 dp (EFF-04): the same line as the plan list, "60 kg × 8–12 reps"
 * with "@8" at its end and the drops on a second line under it. The "Log all" review shows the plan in the set
 * columns instead (`LogRoutineDayScreenTest`).
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class PlanLinesScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val values = PredefinedSetValues(weightKg = 60.0, reps = 8)
    private val plain = PlanSummary(values, RepRange.of(8, 12), Effort.of(8), emptyList())
    private val dropping = plain.copy(drops = listOf(70, 50))

    private fun SemanticsNodeInteraction.bounds(): DpRect = getBoundsInRoot()

    private fun assertLines(count: Int) {
        val lines = composeRule.onAllNodesWithText("60 kg × 8–12 reps", useUnmergedTree = true)
        lines.assertCountEquals(count)
        composeRule.onAllNodesWithText("@8", useUnmergedTree = true).assertCountEquals(count)
        val drops = composeRule.onNodeWithText("then drop to 70%, 50%", useUnmergedTree = true).bounds()
        val last = lines[count - 1].bounds()
        assertTrue("the drops under the last line", drops.top >= last.bottom - 0.5.dp)
        assertTrue("inside the screen", drops.right <= 360.dp)
    }

    @Test
    fun `the day view shows each planned set's line under the exercise`() {
        val plan = ExercisePlanUi(ExerciseType.WEIGHT_AND_REPS, UnitSystem.METRIC, listOf(plain, plain, dropping))
        val state =
            RoutineUiState(
                isLoading = false,
                routines = listOf(RoutineChoice(1, "Upper Lower", true)),
                routineId = 1,
                name = "Upper Lower",
                days =
                    listOf(
                        DayBlock(
                            10,
                            "Upper",
                            listOf(DayExerciseRow(1, 1, "Lat Pulldown", "Back", 0xFF1E88E5.toInt(), 3, plan = plan)),
                        ),
                    ),
            )
        composeRule.setContent { SetsmithTheme { RoutineScreen(state, RoutineActions()) } }

        assertLines(3)
    }
}
