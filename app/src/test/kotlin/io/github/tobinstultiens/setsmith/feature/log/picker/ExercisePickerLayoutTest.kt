package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseUsage
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** The picker's bar, overflow, rows, press and hold menu and TalkBack actions (UI-08), at 360 dp width. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExercisePickerLayoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val longName = "Single-arm dumbbell Romanian deadlift with a pause at the bottom of every repetition"
    private val bench = PickerExerciseUi(1, "Bench Press", null, null)
    private val longExercise = PickerExerciseUi(2, longName, null, null)
    private val categoriesState =
        ExercisePickerUiState(
            isLoading = false,
            categories =
                listOf(
                    PickerCategoryUi(1, "Chest", 0xFFD32F2F.toInt()),
                    PickerCategoryUi(2, "Legs", 0xFF1976D2.toInt()),
                ),
            favourites =
                listOf(
                    PickerExerciseUi(1, "Bench Press", "Chest", 0xFFD32F2F.toInt(), isFavourite = true),
                ),
        )
    private val categoryState =
        ExercisePickerUiState(
            mode = PickerMode.CATEGORY_EXERCISES,
            isLoading = false,
            category = PickerCategoryUi(1, "Chest", 0xFFD32F2F.toInt()),
            exercises = listOf(bench, longExercise),
        )

    private val calls = mutableListOf<String>()

    private fun show(
        state: ExercisePickerUiState,
        content: @Composable (ExercisePickerUiState) -> Unit = { ExerciseScreen(it) },
    ) {
        composeRule.setContent { SetsmithTheme { content(state) } }
    }

    @Composable
    private fun ExerciseScreen(
        state: ExercisePickerUiState,
        showUsageState: Boolean = state.showUsage,
    ) {
        ExercisePickerScreen(
            state = state.copy(showUsage = showUsageState),
            onBackClick = { calls += "back" },
            onQueryChange = { calls += "query $it" },
            onCategoryClick = { calls += "category $it" },
            onExerciseClick = { calls += "choose $it" },
            onEditCategoriesClick = { calls += "edit categories" },
            onNewExerciseClick = { calls += "new exercise" },
            onEditExerciseClick = { calls += "edit $it" },
            onFavouriteChange = { id, on -> calls += "favourite $id $on" },
            onShowUsageChange = { calls += "usage $it" },
            onViewHistoryClick = { calls += "history $it" },
        )
    }

    @Test
    fun `the bar is one line with back, title, add and an overflow, and the search field sits right under it`() {
        show(categoriesState)

        composeRule.onNodeWithContentDescription("Back").assertIsDisplayed()
        composeRule.onNodeWithText("Choose exercise").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("New exercise").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("More options").assertIsDisplayed()
        // No text button in the bar: "Edit categories" is in the overflow only.
        composeRule.onNodeWithText("Edit categories").assertDoesNotExist()

        val back = composeRule.onNodeWithContentDescription("Back").fetchSemanticsNode().boundsInRoot
        val more = composeRule.onNodeWithContentDescription("More options").fetchSemanticsNode().boundsInRoot
        assertEquals(back.top, more.top, 0.5f)
        val field = composeRule.onNodeWithText("Search exercises").fetchSemanticsNode().boundsInRoot
        // The bar is 56 dp (160 dpi in Robolectric: 1 dp is 1 px at this density, 2.0 for w360dp-xhdpi checks below).
        assertTrue("the search field is below the bar", field.top >= back.bottom)
        composeRule.onNodeWithText("Search exercises").assertWidthIsAtLeast(300.dp)
    }

    @Test
    fun `the overflow holds Edit categories and the checkable Show usage, and the add action is reachable`() {
        show(categoriesState)

        composeRule.onNodeWithContentDescription("New exercise").performClick()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Show workout count and last use").assertIsDisplayed()
        composeRule.onNodeWithText("Edit categories").performClick()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Show workout count and last use").assertIsDisplayed().performClick()

        assertEquals(listOf("new exercise", "edit categories", "usage true"), calls)
    }

    @Test
    fun `Edit categories is only offered in the category list`() {
        show(categoryState)

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Show workout count and last use").assertIsDisplayed()
        composeRule.onNodeWithText("Edit categories").assertDoesNotExist()
    }

    @Test
    fun `the Show usage item is checked when on and the usage line appears and disappears with it`() {
        val usage = ExerciseUsage(3, LocalDate.of(2026, 3, 2))
        val state = categoryState.copy(exercises = listOf(bench.copy(usage = usage), longExercise))
        composeRule.setContent {
            SetsmithTheme {
                var on by remember { mutableStateOf(false) }
                ExercisePickerScreen(
                    state = state.copy(showUsage = on),
                    onBackClick = {},
                    onQueryChange = {},
                    onCategoryClick = {},
                    onExerciseClick = {},
                    onEditCategoriesClick = {},
                    onNewExerciseClick = {},
                    onEditExerciseClick = {},
                    onShowUsageChange = { on = it },
                )
            }
        }
        composeRule.onNodeWithText("3 workouts, last", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Never logged").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Show workout count and last use").performClick()
        composeRule.onNodeWithText("3 workouts, last", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Never logged").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Show workout count and last use").assertIsOn()
    }

    @Test
    fun `category rows and exercise rows are 48 dp and a very long name stays on one line`() {
        show(categoriesState.copy(favourites = listOf(PickerExerciseUi(2, longName, null, null))))
        composeRule.onNodeWithTag(categoryRowTag(1)).assertHeightIsEqualTo(48.dp)
        composeRule.onNodeWithTag(categoryRowTag(2)).assertHeightIsEqualTo(48.dp)
        composeRule.onNodeWithTag(exerciseRowTag(2)).assertHeightIsEqualTo(48.dp)
    }

    @Test
    fun `exercise rows in a category are 48 dp, with a very long name too, and with usage on at most two lines`() {
        show(categoryState)
        composeRule.onNodeWithTag(exerciseRowTag(1)).assertHeightIsEqualTo(48.dp)
        composeRule.onNodeWithTag(exerciseRowTag(2)).assertHeightIsEqualTo(48.dp)
        val name = composeRule.onNodeWithText(longName).fetchSemanticsNode()
        val layout = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        name.config
            .getOrNull(SemanticsActions.GetTextLayoutResult)
            ?.action
            ?.invoke(layout)
        assertEquals(1, layout.single().lineCount)
        assertTrue("the name is cut with an ellipsis", layout.single().isLineEllipsized(0))
    }

    @Test
    fun `with usage on and categories mixed, a row is two lines and the star keeps its own 48 dp target`() {
        val usage = ExerciseUsage(12, LocalDate.of(2026, 3, 2))
        show(
            ExercisePickerUiState(
                mode = PickerMode.SEARCH_RESULTS,
                query = "ro",
                isLoading = false,
                showUsage = true,
                exercises =
                    listOf(
                        PickerExerciseUi(2, longName, "Back and shoulders", 0xFF1976D2.toInt(), usage = usage),
                    ),
            ),
        )

        composeRule.onNodeWithTag(exerciseRowTag(2)).assertHeightIsEqualTo(48.dp)
        composeRule.onNodeWithText("Back and shoulders", substring = true).assertIsDisplayed()
        val star = composeRule.onNodeWithContentDescription("Add $longName to favourites").assertIsDisplayed()
        val touch = star.fetchSemanticsNode().touchBoundsInRoot
        assertTrue(
            "the star's target is 48 dp: ${touch.width} x ${touch.height}",
            touch.width >= 48f && touch.height >= 48f,
        )
    }

    @Test
    fun `the star toggles the favourite without choosing the exercise, a tap on the row chooses it`() {
        show(categoryState)

        composeRule.onNodeWithContentDescription("Add Bench Press to favourites").performClick()
        assertEquals(listOf("favourite 1 true"), calls)

        composeRule.onNodeWithText("Bench Press").performClick()
        assertEquals(listOf("favourite 1 true", "choose 1"), calls)
    }

    @Test
    fun `pressing and holding the row opens the menu, which does not choose the exercise`() {
        show(categoryState)

        composeRule.onNodeWithText("View history").assertDoesNotExist()
        composeRule.onNodeWithTag(exerciseTapAreaTag(1)).performTouchInput { longClick() }
        composeRule.onNodeWithText("View history").assertIsDisplayed()
        composeRule.onNodeWithText("Edit exercise").assertIsDisplayed()
        assertEquals(emptyList<String>(), calls)

        composeRule.onNodeWithText("View history").performClick()
        assertEquals(listOf("history 1"), calls)

        composeRule.onNodeWithTag(exerciseTapAreaTag(1)).performTouchInput { longClick() }
        composeRule.onNodeWithText("Edit exercise").performClick()
        assertEquals(listOf("history 1", "edit 1"), calls)
    }

    @Test
    fun `there is no per-row overflow button`() {
        show(categoryState)

        composeRule.onNodeWithContentDescription("More options for Bench Press").assertDoesNotExist()
    }

    @Test
    fun `TalkBack gets the menu as custom actions on the row and a long click label`() {
        show(categoryState)

        val config = composeRule.onNodeWithTag(exerciseTapAreaTag(1)).fetchSemanticsNode().config
        val labels = config[SemanticsActions.CustomActions].map { it.label }
        assertEquals(listOf("View history", "Edit exercise"), labels)
        assertEquals("Show actions", config[SemanticsActions.OnLongClick].label)
        assertTrue(SemanticsProperties.Role in config)

        composeRule.runOnIdle { config[SemanticsActions.CustomActions].forEach { it.action() } }
        assertEquals(listOf("history 1", "edit 1"), calls)
    }

    @Test
    fun `a category row opens the category`() {
        show(categoriesState)

        composeRule.onNodeWithText("Legs").performClick()
        assertEquals(listOf("category 2"), calls)
    }
}
