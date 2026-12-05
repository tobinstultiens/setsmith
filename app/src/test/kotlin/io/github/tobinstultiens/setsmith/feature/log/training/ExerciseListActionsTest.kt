package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.height
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.shared.LocalClock
import io.github.tobinstultiens.setsmith.shared.SupersetLabel
import io.github.tobinstultiens.setsmith.shared.supersetBarTag
import io.github.tobinstultiens.setsmith.shared.supersetHeaderTag
import io.github.tobinstultiens.setsmith.shared.workoutExerciseCheckTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock

/**
 * The list of the day's exercises that the training screen's title opens (GAP-03), on a 360 dp wide screen: each
 * exercise's set count, the current exercise's check and state, supersets with their bar and name, and the three
 * actions that stay in view under a long list.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class ExerciseListActionsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val calls = mutableListOf<String>()
    private val arms = SupersetLabel(7, "Arms", CategoryRules.palette[4], listOf(2, 3))

    private fun state(
        exercises: List<DayExerciseUi>,
        markSetsComplete: Boolean = false,
    ) = trackState(ExerciseType.WEIGHT_AND_REPS, markSetsComplete = markSetsComplete).copy(dayExercises = exercises)

    private fun day(
        id: Long,
        name: String,
        progress: CompletionProgress,
        current: Boolean = false,
        superset: SupersetLabel? = null,
    ) = DayExerciseUi(id, name, progress, isCurrent = current, canMove = progress.total > 0, superset = superset)

    private fun show(
        state: TrainingUiState,
        open: Boolean = true,
    ) {
        composeRule.setContent {
            SetsmithTheme {
                CompositionLocalProvider(LocalClock provides Clock.systemDefaultZone()) {
                    TrainingScreen(
                        state = state,
                        onBackClick = {},
                        onWeightChange = {},
                        onRepsChange = {},
                        onDistanceChange = {},
                        onDistanceUnitChange = {},
                        onDurationChange = {},
                        onSaveClick = {},
                        onClearClick = {},
                        onUpdateClick = {},
                        onDeleteClick = {},
                        onDeleteConfirm = {},
                        onDeleteDismiss = {},
                        onSetClick = {},
                        onCommentClick = {},
                        onCommentChange = {},
                        onCommentSave = {},
                        onCommentDelete = {},
                        onCommentDismiss = {},
                        historyTab = {},
                        onExerciseClick = { calls += "open $it" },
                        exerciseList =
                            DayExerciseActions(
                                onAddExercise = { calls += "add" },
                                onAddToSuperset = { calls += "superset" },
                                onHome = { calls += "home" },
                            ),
                    )
                }
            }
        }
        if (open) composeRule.openExerciseList()
    }

    private val mixed =
        listOf(
            day(1, "Squat", CompletionProgress(2, 3), current = true),
            day(2, "Curl", CompletionProgress(0, 1)),
            day(3, "Pushdown", CompletionProgress(1, 4)),
        )

    private val withoutSets =
        listOf(day(1, "Squat", CompletionProgress(0, 0), current = true), day(2, "Curl", CompletionProgress(0, 2)))

    @Test
    fun `each exercise shows its number of sets, one and several`() {
        show(state(mixed))

        composeRule.onNodeWithText("3 sets").assertIsDisplayed()
        composeRule.onNodeWithText("1 set").assertIsDisplayed()
        composeRule.onNodeWithText("4 sets").assertIsDisplayed()
    }

    @Test
    fun `the open exercise before its first set shows 0 sets`() {
        show(state(withoutSets))

        composeRule.onNodeWithText("0 sets").assertIsDisplayed()
        composeRule.onNodeWithText("2 sets").assertIsDisplayed()
    }

    @Test
    fun `with mark sets complete on each exercise shows completed of total`() {
        show(state(mixed, markSetsComplete = true))

        composeRule.onNodeWithText("2/3").assertIsDisplayed()
        composeRule.onNodeWithText("0/1").assertIsDisplayed()
        composeRule.onNodeWithText("1/4").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("2 of 3 sets done").assertExists()
        composeRule.onNodeWithText("3 sets").assertDoesNotExist()
    }

    @Test
    fun `the current exercise has a check and is read as the current exercise, the others have neither`() {
        show(state(mixed))

        composeRule.onNodeWithTag(workoutExerciseCheckTag(1), useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag(workoutExerciseCheckTag(2), useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNode(hasText("Squat") and hasStateDescription("Current exercise")).assertExists()
        composeRule.onNode(hasText("Curl") and hasStateDescription("Current exercise")).assertDoesNotExist()
    }

    @Test
    fun `tapping another exercise opens it and closes the list, tapping the current one only closes it`() {
        show(state(mixed))
        composeRule.onNodeWithText("Curl").performClick()
        assertEquals(listOf("open 2"), calls)
        composeRule.onNodeWithText("Exercises of the day").assertDoesNotExist()

        composeRule.openExerciseList()
        composeRule.onNodeWithText("Squat").performClick()
        assertEquals(listOf("open 2"), calls)
        composeRule.onNodeWithText("Exercises of the day").assertDoesNotExist()
    }

    @Test
    fun `members of a superset are grouped under its name with its bar`() {
        show(
            state(
                listOf(
                    day(1, "Squat", CompletionProgress(0, 3), current = true),
                    day(2, "Curl", CompletionProgress(0, 1), superset = arms),
                    day(3, "Pushdown", CompletionProgress(0, 2), superset = arms),
                ),
            ),
        )

        composeRule.onNodeWithTag(supersetHeaderTag(7)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Superset Arms, 2 exercises").assertExists()
        composeRule.onNodeWithTag(supersetBarTag(2)).assertIsDisplayed()
        composeRule.onNodeWithTag(supersetBarTag(3)).assertIsDisplayed()
        composeRule.onNodeWithTag(supersetBarTag(1)).assertDoesNotExist()
        composeRule.onNode(hasText("Curl") and hasStateDescription("In superset Arms")).assertExists()
        val header = composeRule.onNodeWithTag(supersetHeaderTag(7)).getUnclippedBoundsInRoot()
        val curl = composeRule.onNodeWithText("Curl").getUnclippedBoundsInRoot()
        val squat = composeRule.onNodeWithText("Squat").getUnclippedBoundsInRoot()
        assertTrue("the name is above its first member", header.bottom <= curl.top)
        assertTrue("an exercise outside the superset is not under its name", squat.bottom <= header.top)
    }

    @Test
    fun `the three actions are labelled buttons of at least 48 dp`() {
        show(state(mixed))

        val actions =
            listOf(
                DAY_ADD_EXERCISE_TAG to "Add exercise",
                DAY_ADD_TO_SUPERSET_TAG to "Add to superset",
                DAY_HOME_TAG to "Home",
            )
        for ((tag, label) in actions) {
            val action = composeRule.onNodeWithTag(tag)
            action.assertIsDisplayed().assertHasClickAction()
            composeRule.onNode(hasText(label)).assertIsDisplayed()
            assertTrue("$label is at least 48 dp high", action.getUnclippedBoundsInRoot().height.value >= 48f)
        }
    }

    private fun assertActionCloses(
        tag: String,
        call: String,
    ) {
        show(state(mixed))
        composeRule.onNodeWithTag(tag).performClick()
        assertEquals(listOf(call), calls)
        composeRule.onNodeWithText("Exercises of the day").assertDoesNotExist()
    }

    @Test
    fun `add exercise closes the list and opens the picker for the day`() =
        assertActionCloses(DAY_ADD_EXERCISE_TAG, "add")

    @Test
    fun `add to superset closes the list and starts the superset flow`() =
        assertActionCloses(DAY_ADD_TO_SUPERSET_TAG, "superset")

    @Test
    fun `home closes the list and returns to the day`() = assertActionCloses(DAY_HOME_TAG, "home")

    @Test
    fun `add to superset does nothing before the current exercise has a set`() {
        show(state(withoutSets))

        composeRule.onNodeWithTag(DAY_ADD_TO_SUPERSET_TAG).assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithTag(DAY_ADD_EXERCISE_TAG).assertIsEnabled()
        assertFalse(calls.contains("superset"))
    }

    @Test
    fun `a long list scrolls above the actions, which stay in view`() {
        val many = (1L..10L).map { day(it, "Exercise $it", CompletionProgress(0, 3), current = it == 1L) }
        show(state(many))

        for (tag in listOf(DAY_ADD_EXERCISE_TAG, DAY_ADD_TO_SUPERSET_TAG, DAY_HOME_TAG)) {
            composeRule.onNodeWithTag(tag).assertIsDisplayed()
        }
        composeRule.onNodeWithText("Exercise 1").assertIsDisplayed()
        val list = composeRule.onNodeWithText("Exercise 1").getUnclippedBoundsInRoot()
        val actions = composeRule.onNodeWithTag(DAY_ADD_EXERCISE_TAG).getUnclippedBoundsInRoot()
        assertTrue("the list is above the actions", list.bottom <= actions.top)
    }

    @Test
    fun `the top bar is 56 dp high with the list open`() {
        show(state(mixed), open = false)
        val closed =
            composeRule
                .onNodeWithTag(EXERCISE_TOP_BAR_TAG)
                .getUnclippedBoundsInRoot()
                .height.value
        composeRule.openExerciseList()

        composeRule.onNodeWithText("Exercises of the day").assertIsDisplayed()
        assertEquals(56f, closed, 0.5f)
        assertEquals(
            closed,
            composeRule
                .onNodeWithTag(EXERCISE_TOP_BAR_TAG)
                .getUnclippedBoundsInRoot()
                .height.value,
            0.5f,
        )
    }
}
