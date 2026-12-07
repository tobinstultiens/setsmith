package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.navigation.CalendarKey
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * The room the day panel gets under the month grid (#146): two whole exercise lines under a six-row month at
 * 360 x 640 dp, a "+N more" line for the others, no text cut in half at font scale 1.3, 48 dp day targets, and no
 * "+N more" where a taller screen has the room.
 */
@Config(qualifiers = "w360dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class CalendarDayPanelFitTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val clock = fixedClock("2026-12-02T12:00:00Z")
    private val settings = FakeSettingsRepository()
    private val chest = Category(id = 1, name = "Chest", color = 0xFFE53935.toInt())
    private val back = Category(id = 2, name = "Back", color = 0xFF1E88E5.toInt())
    private val bench = exercise(1, "Bench Press", 1)
    private val row = exercise(2, "Barbell Row", 2)
    private val press = exercise(3, "Overhead Press", 1)
    private val pullUp = exercise(4, "Pull Up", 2)
    private val longName = exercise(5, "Barbell Bench Press with a Pause at the Chest", 1)
    private val exercises = FakeExerciseRepository(listOf(bench, row, press, pullUp, longName))
    private val categories = FakeCategoryRepository(listOf(chest, back))
    private val workouts = FakeWorkoutRepository()
    private val times = FakeWorkoutTimeRepository(workouts)
    private val supersets = FakeSupersetRepository(workouts)

    private fun exercise(
        id: Long,
        name: String,
        category: Long,
    ) = Exercise(id = id, name = name, categoryId = category, type = ExerciseType.WEIGHT_AND_REPS)

    private fun log(
        exercise: Exercise,
        date: LocalDate,
    ) = runBlocking {
        workouts.addSet(WorkoutSet(exerciseId = exercise.id, date = date, weightKg = 60.0, reps = 5))
    }

    // August 2026 starts on a Saturday: six weeks with Monday first. December 2026 has five.
    private val august12 = LocalDate.of(2026, 8, 12)
    private val december1 = LocalDate.of(2026, 12, 1)

    private fun logFour(date: LocalDate) = listOf(bench, row, press, pullUp).forEach { log(it, date) }

    @Composable
    private fun TestCalendar(key: CalendarKey) {
        val viewModel =
            remember(key) {
                CalendarViewModel(
                    key,
                    SavedStateHandle(),
                    CurrentDate(clock),
                    settings,
                    workouts,
                    workouts,
                    exercises,
                    ObserveCategoriesInOrderUseCase(categories, settings),
                    supersets,
                    times,
                )
            }
        CalendarRoute(key, {}, {}, {}, {}, viewModel)
    }

    private fun show(
        date: LocalDate,
        fontScale: Float = 1f,
    ) {
        composeRule.setContent {
            SetsmithTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    TestCalendar(CalendarKey(date = date.toString()))
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun grid() = composeRule.onNodeWithTag(MONTH_PAGER_TAG).getBoundsInRoot()

    private fun more() = composeRule.onNodeWithTag(DAY_PANEL_MORE_TAG)

    /** Every text on the screen is either drawn whole or not at all: none is cut by the edge of what holds it. */
    private fun assertNoTextCut() {
        val texts = composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), true)
        val count = texts.fetchSemanticsNodes().size
        assertTrue(count > 0)
        for (index in 0 until count) {
            val node = texts[index]
            val clipped = node.getBoundsInRoot()
            val whole = node.getUnclippedBoundsInRoot()
            val text = node.fetchSemanticsNode().config[SemanticsProperties.Text].joinToString()
            if (clipped.height > 0.dp) {
                assertEquals("\"$text\" is cut: shows $clipped of $whole", whole.top.value, clipped.top.value, 0.5f)
                assertEquals(
                    "\"$text\" is cut: shows $clipped of $whole",
                    whole.bottom.value,
                    clipped.bottom.value,
                    0.5f,
                )
            }
        }
    }

    @Test
    fun `a six row month at 360 by 640 dp shows two lines and +2 more for a day with four exercises`() {
        logFour(august12)
        show(august12)

        val open = composeRule.onNodeWithText("Open day").assertIsDisplayed().getBoundsInRoot()
        val first = composeRule.onNodeWithText("Bench Press").assertIsDisplayed().getBoundsInRoot()
        val second = composeRule.onNodeWithText("Barbell Row").assertIsDisplayed().getBoundsInRoot()
        assertTrue(first.bottom <= second.top)
        val moreLine = more().assertIsDisplayed().assertTextEquals("+2 more exercises").getBoundsInRoot()
        assertTrue("second line ${second.bottom}, more ${moreLine.top}", second.bottom <= moreLine.top)
        assertTrue("more ${moreLine.bottom}, Open day ${open.top}", moreLine.bottom <= open.top)
        assertTrue(open.bottom <= 640.dp)
        composeRule.onNodeWithText("Overhead Press").assertIsNotDisplayed()
        assertTrue(
            "grid ${grid().bottom}",
            grid().bottom <= composeRule.onNodeWithTag(DAY_PANEL_TAG).getBoundsInRoot().top,
        )
        assertNoTextCut()
    }

    @Test
    fun `the hidden lines stay reachable by scrolling and the more line counts what is out of view`() {
        logFour(august12)
        show(august12)

        composeRule.onNodeWithTag(DAY_PANEL_BLOCK_TAG).performScrollToNode(hasText("Pull Up"))

        composeRule.onNodeWithText("Pull Up").assertIsDisplayed()
        composeRule.onNodeWithText("Bench Press").assertIsNotDisplayed()
        // The lines above are counted now; a line the scroll cut in half counts too.
        more().assertIsDisplayed().assertTextContains("more exercises", substring = true)
        composeRule.onNodeWithText("Open day").assertIsDisplayed()
    }

    @Test
    fun `TalkBack reads the more line as the number of exercises not shown, singular and plural`() {
        logFour(august12)
        show(august12)

        more().assertContentDescriptionEquals("2 more exercises not shown. Scroll the list or open the day.")
    }

    @Test
    fun `one hidden exercise is singular`() {
        listOf(bench, row, press).forEach { log(it, august12) }
        show(august12)

        more()
            .assertTextEquals("+1 more exercise")
            .assertContentDescriptionEquals("1 more exercise not shown. Scroll the list or open the day.")
    }

    @Test
    fun `a day whose lines all fit has no more line`() {
        log(bench, august12)
        log(row, august12)
        show(august12)

        composeRule.onNodeWithText("Barbell Row").assertIsDisplayed()
        more().assertDoesNotExist()
    }

    @Test
    fun `a five row month keeps its 50 dp cells`() {
        logFour(december1)
        show(december1)

        assertEquals(258.dp, grid().height)
        composeRule.onNodeWithTag("calendar-day-2026-12-01").assertIsDisplayed()
        assertEquals(
            50f,
            composeRule
                .onNodeWithTag("calendar-day-2026-12-01")
                .getBoundsInRoot()
                .height.value,
            0.5f,
        )
        composeRule.onNodeWithText("Barbell Row").assertIsDisplayed()
        assertNoTextCut()
    }

    @Test
    fun `a six row month's smaller cells keep a 48 dp touch target and their number and dots`() {
        logFour(august12)
        show(august12)

        val density = composeRule.density.density
        for (day in listOf("2026-08-01", "2026-08-12", "2026-08-31")) {
            val node = composeRule.onNodeWithTag("calendar-day-$day").fetchSemanticsNode()
            val drawn = node.boundsInRoot.height / density
            val touch = node.touchBoundsInRoot
            assertTrue("$day is drawn $drawn dp high", drawn < 50f)
            assertTrue("$day touch height ${touch.height / density}", touch.height / density >= 47.5f)
            assertTrue("$day touch width ${touch.width / density}", touch.width / density >= 47.5f)
        }
        composeRule.onAllNodesWithTag("calendar-dot-2026-08-12", useUnmergedTree = true)[0].assertIsDisplayed()
        assertNoTextCut()
    }

    @Test
    fun `at font scale 1_3 no text is cut in a six row month`() {
        logFour(august12)
        show(august12, fontScale = 1.3f)

        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
        more().assertIsDisplayed()
        composeRule.onNodeWithText("Open day").assertIsDisplayed()
        assertNoTextCut()
    }

    @Test
    fun `at font scale 1_3 a long name wraps whole inside its line, with room above and below`() {
        log(longName, august12)
        log(bench, august12)
        show(august12, fontScale = 1.3f)

        val name =
            composeRule
                .onNodeWithText(
                    longName.name,
                    useUnmergedTree = true,
                ).assertIsDisplayed()
                .getBoundsInRoot()
        assertTrue("the name wraps: ${name.height}", name.height > 40.dp)
        val block = composeRule.onNodeWithTag(DAY_PANEL_BLOCK_TAG).getBoundsInRoot()
        assertTrue("name top ${name.top}, block top ${block.top}", name.top - block.top >= 8.dp)
        val line = composeRule.onNodeWithText(longName.name).getBoundsInRoot()
        assertTrue("name bottom ${name.bottom}, line bottom ${line.bottom}", line.bottom - name.bottom >= 8.dp)
        assertNoTextCut()
    }

    @Test
    @Config(qualifiers = "w411dp-h731dp")
    fun `a taller screen shows all four lines of a five row month without a more line`() {
        logFour(december1)
        show(december1)

        for (name in listOf("Bench Press", "Barbell Row", "Overhead Press", "Pull Up")) {
            composeRule.onNodeWithText(name).assertIsDisplayed()
        }
        more().assertDoesNotExist()
        assertNoTextCut()
    }

    @Test
    @Config(qualifiers = "w411dp-h731dp")
    fun `a taller screen keeps the 50 dp cells of a six row month`() {
        logFour(august12)
        show(august12)

        assertEquals(310.dp, grid().height)
        composeRule.onNodeWithText("Barbell Row").assertIsDisplayed()
    }
}
