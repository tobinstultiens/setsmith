package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.calc.RelativeDay
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.navigation.DrawerDestination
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
 * The navigation drawer of the home screen (UI-02) and the overflow menu that keeps only the workout's actions, on a
 * [HomeUiState] directly: the items and their order, the open area, what each item reports, Back, rotation, the day
 * swipe next to it, and what TalkBack is told. Native graphics so sizes mean something, at 360 dp.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xxhdpi")
@RunWith(RobolectricTestRunner::class)
class HomeDrawerScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val today = LocalDate.of(2026, 12, 2)
    private val chosen = mutableListOf<DrawerDestination>()
    private var previousDays = 0
    private var nextDays = 0

    private val labels =
        listOf(
            "Workout log",
            "Calendar",
            "Routines",
            "Exercises",
            "Body tracker",
            "Analysis",
            "Goals",
            "Plate calculator",
            "Backup and export",
            "Settings",
        )

    private fun state(
        withSets: Boolean = false,
        withPrevious: Boolean = false,
    ) = HomeUiState(
        date = today,
        relativeDay = RelativeDay.TODAY,
        isLoading = false,
        exercises =
            if (withSets) {
                listOf(
                    HomeExerciseUi(
                        exerciseId = 1,
                        name = "Bench Press",
                        type = ExerciseType.WEIGHT_AND_REPS,
                        categoryName = "Chest",
                        categoryColor = 0xFFE53935.toInt(),
                        sets =
                            listOf(
                                NumberedSet(
                                    1,
                                    WorkoutSet(id = 1, exerciseId = 1, date = today, weightKg = 60.0, reps = 8),
                                ),
                            ),
                    ),
                )
            } else {
                emptyList()
            },
        transfer = HomeTransferUi(previousWorkout = today.minusDays(2).takeIf { withPrevious }),
    )

    private fun setContent(
        state: HomeUiState = state(),
        restoration: StateRestorationTester? = null,
    ) {
        val content: @androidx.compose.runtime.Composable () -> Unit = {
            SetsmithTheme {
                HomeScreen(
                    state = state,
                    onPreviousDayClick = { previousDays++ },
                    onNextDayClick = { nextDays++ },
                    onTodayClick = {},
                    onCalendarClick = {},
                    onAddExerciseClick = {},
                    onExerciseClick = {},
                    onDrawerItemClick = { chosen += it },
                )
            }
        }
        if (restoration != null) restoration.setContent(content) else composeRule.setContent(content)
    }

    private fun openDrawer() = composeRule.onNodeWithContentDescription("Open navigation").performClick()

    private fun pressBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    private fun items() = composeRule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))

    private fun itemLabels() =
        items().fetchSemanticsNodes().map { node ->
            node.config
                .getOrNull(SemanticsProperties.Text)
                ?.first()
                ?.text
                .orEmpty()
        }

    @Test
    fun `the menu icon at the top left opens a drawer with the areas in order, the open area first and marked`() {
        setContent()
        composeRule.onNodeWithText("Workout log").assertIsNotDisplayed()

        openDrawer()

        assertEquals(labels, itemLabels())
        // The header is the app's name alone: the title of the bar and the header of the drawer.
        composeRule.onAllNodes(hasText("Setsmith")).assertCountEquals(2)
        composeRule.onAllNodes(hasText("Friday, December 4")).assertCountEquals(0)
    }

    @Test
    fun `a divider separates the areas from backup and settings, and every row is at least 48 dp high`() {
        setContent()
        openDrawer()
        val density = composeRule.density.density

        val bounds = items().fetchSemanticsNodes().map { it.boundsInRoot }
        for ((label, box) in labels.zip(bounds)) {
            assertTrue("$label is ${box.height / density} dp high", box.height / density >= 48f)
        }
        val gaps = bounds.zipWithNext { above, below -> below.top - above.bottom }
        val beforeBackup = gaps[labels.indexOf("Backup and export") - 1]
        assertTrue("divider gap $beforeBackup", beforeBackup > (gaps.filterIndexed { i, _ -> i != 7 }.max()))
    }

    private fun labelWeight(label: String): FontWeight? {
        val layouts = mutableListOf<TextLayoutResult>()
        val node = composeRule.onNode(hasText(label) and !hasClickAction(), useUnmergedTree = true).fetchSemanticsNode()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts
            .first()
            .layoutInput.style.fontWeight
    }

    @Test
    fun `the open area is selected and the others are not, and the label is told apart by more than colour`() {
        setContent()
        openDrawer()

        composeRule.onNodeWithText("Workout log").assertIsSelected()
        for (label in labels.drop(1)) composeRule.onNodeWithText(label).assertIsNotSelected()
        assertEquals(FontWeight.Bold, labelWeight("Workout log"))
        assertTrue(labelWeight("Calendar") != FontWeight.Bold)
    }

    @Test
    fun `every other item reports its destination and shuts the drawer, the open area only shuts it`() {
        setContent()

        for (label in labels.drop(1)) {
            openDrawer()
            composeRule.onNodeWithText(label).performClick()
            composeRule.onNodeWithText(label).assertIsNotDisplayed()
        }
        assertEquals(DrawerDestination.entries.drop(1), chosen)

        openDrawer()
        composeRule.onNodeWithText("Workout log").performClick()
        composeRule.waitForIdle()
        assertEquals("the log is where we are: nothing to open", 9, chosen.size)
        composeRule.onNodeWithText("Workout log").assertIsNotDisplayed()
    }

    @Test
    fun `back closes an open drawer and stays on the home screen`() {
        setContent()
        openDrawer()
        composeRule.onNodeWithText("Settings").assertIsDisplayed()

        pressBack()

        composeRule.onNodeWithText("Settings").assertIsNotDisplayed()
        composeRule.onNodeWithText("Today").assertIsDisplayed()
        assertTrue(chosen.isEmpty())
    }

    @Test
    fun `an open drawer is still open after a recreation, a closed one still closed`() {
        val restoration = StateRestorationTester(composeRule)
        setContent(restoration = restoration)
        restoration.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Workout log").assertIsNotDisplayed()

        openDrawer()
        composeRule.onNodeWithText("Workout log").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("Workout log").assertIsDisplayed()
        composeRule.onNodeWithText("Settings").assertIsDisplayed()
    }

    @Test
    fun `the day swipe works with the drawer closed, and a swipe never opens the drawer`() {
        setContent()

        composeRule.onRoot().performTouchInput { swipeRight() }
        composeRule.onRoot().performTouchInput { swipeLeft() }
        composeRule.onRoot().performTouchInput { swipeLeft() }

        assertEquals(1, previousDays)
        assertEquals(2, nextDays)
        composeRule.onNodeWithText("Workout log").assertIsNotDisplayed()

        // After the drawer was opened and shut again the swipe still turns the day.
        openDrawer()
        composeRule.onNodeWithText("Workout log").assertIsDisplayed()
        pressBack()
        composeRule.onNodeWithText("Workout log").assertIsNotDisplayed()
        composeRule.onRoot().performTouchInput { swipeLeft() }
        assertEquals(3, nextDays)
    }

    @Test
    fun `the menu icon is a button with a description and a 48 dp target, the calendar and add stay in the bar`() {
        setContent()
        val density = composeRule.density.density

        composeRule
            .onNodeWithContentDescription("Open navigation")
            .assertContentDescriptionEquals("Open navigation")
            .assertHasClickAction()
        val touch = composeRule.onNodeWithContentDescription("Open navigation").fetchSemanticsNode().touchBoundsInRoot
        assertTrue(touch.width / density >= 48f - 0.5f && touch.height / density >= 48f - 0.5f)
        // At the start of the bar, before the title.
        val title =
            composeRule
                .onAllNodes(hasText("Setsmith"))
                .fetchSemanticsNodes()
                .map { it.boundsInRoot }
                .first { it.left >= 0f }
        assertTrue(touch.right <= title.left + 1f)
        composeRule.onNodeWithContentDescription("Calendar").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Add exercise").assertIsDisplayed()
    }

    @Test
    fun `talkback is told the drawer is navigation, its rows are tabs and the open area is selected`() {
        setContent()
        openDrawer()

        val panes =
            composeRule
                .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle))
                .fetchSemanticsNodes()
                .map { it.config[SemanticsProperties.PaneTitle] }
        assertTrue(panes.toString(), "Navigation" in panes)
        val roles = items().fetchSemanticsNodes().map { it.config.getOrNull(SemanticsProperties.Role) }
        assertEquals(List(labels.size) { Role.Tab }, roles)
        assertEquals(
            listOf(true) + List(labels.size - 1) { false },
            items().fetchSemanticsNodes().map { it.config[SemanticsProperties.Selected] },
        )
        for (node in items().fetchSemanticsNodes()) {
            // The icons are decoration: the row is read by its label alone.
            assertTrue(node.config.getOrNull(SemanticsProperties.ContentDescription) == null)
        }
    }

    private fun overflowItems(): List<String> {
        composeRule.onNodeWithContentDescription("More options").performClick()
        return composeRule
            .onAllNodes(hasClickAction() and hasAnyAncestor(isPopup()))
            .fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.Text].joinToString(" ") { text -> text.text } }
    }

    @Test
    fun `the overflow menu has the workout actions only`() {
        setContent(state(withSets = true, withPrevious = true))

        assertEquals(
            listOf(
                "Comment workout",
                "Workout time",
                "Copy workout",
                "Copy previous workout",
                "Copy superset",
                "Move workout",
                "Share workout",
            ),
            overflowItems(),
        )
        for (area in labels - "Workout log") {
            composeRule.onAllNodes(hasText(area) and hasAnyAncestor(isPopup())).assertCountEquals(0)
        }
    }

    @Test
    fun `without sets or an earlier workout the overflow menu keeps its enabling rules`() {
        setContent(state(withSets = false, withPrevious = false))

        assertEquals(
            listOf("Comment workout", "Workout time", "Copy workout", "Copy superset"),
            overflowItems(),
        )
    }
}
