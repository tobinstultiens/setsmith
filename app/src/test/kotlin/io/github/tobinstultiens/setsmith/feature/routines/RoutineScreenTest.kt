package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.shared.SupersetLabel
import io.github.tobinstultiens.setsmith.shared.supersetBarTag
import io.github.tobinstultiens.setsmith.shared.supersetHeaderTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The routine screen drawn from a state, as in the example screen 7: blocks, rows, the title's list, edit mode. */
@Config(qualifiers = "w360dp-h800dp")
@RunWith(RobolectricTestRunner::class)
class RoutineScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val pair = SupersetLabel(1, "Pull pair", 0xFF7B1FA2.toInt(), listOf(2, 3))
    private val state =
        RoutineUiState(
            isLoading = false,
            routines = listOf(RoutineChoice(1, "Upper Lower", true), RoutineChoice(2, "Push Pull Legs", false)),
            routineId = 1,
            name = "Upper Lower",
            notes = "Four days a week",
            days =
                listOf(
                    DayBlock(
                        10,
                        "Upper",
                        listOf(
                            DayExerciseRow(1, 1, "Barbell Bench Press", "Chest", 0xFFE53935.toInt(), 3),
                            DayExerciseRow(2, 2, "Barbell Row", "Back", 0xFF1E88E5.toInt(), 3, superset = pair),
                            DayExerciseRow(3, 3, "Pull-up", "Back", 0xFF1E88E5.toInt(), 1, superset = pair),
                            DayExerciseRow(4, 4, "Hanging Leg Raise", "Abs", 0xFFF9A825.toInt(), 0),
                        ),
                    ),
                    DayBlock(11, "Lower", listOf(DayExerciseRow(5, 5, "Barbell Squat", "Legs", 0xFF6D4C41.toInt(), 4))),
                ),
        )

    private fun show(
        state: RoutineUiState,
        actions: RoutineActions = RoutineActions(),
    ) = composeRule.setContent { SetsmithTheme { RoutineScreen(state, actions) } }

    @Test
    fun `every day is a block with its name, Log all, and its exercises with set counts`() {
        show(state)

        composeRule.onNodeWithText("Upper Lower").assertIsDisplayed()
        composeRule.onNodeWithText("Four days a week").assertIsDisplayed()
        composeRule.onNodeWithTag(dayBlockTag(10)).assertIsDisplayed()
        composeRule.onNodeWithTag(dayBlockTag(11)).assertIsDisplayed()
        composeRule.onNodeWithText("Barbell Bench Press").assertIsDisplayed()
        composeRule.onAllNodesWithText("3 sets").assertCountEquals(2)
        composeRule.onNodeWithText("1 set").assertIsDisplayed()
        composeRule.onNodeWithText("4 sets").assertIsDisplayed()
        composeRule.onNodeWithText("No sets yet").assertIsDisplayed()
        composeRule.onAllNodesWithText("Log all").assertCountEquals(2)
        // No edit controls outside edit mode.
        composeRule.onAllNodesWithText("Add day").assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Edit routine").assertIsDisplayed()
        composeRule.onNodeWithText("Log all adds a day", substring = true).assertIsDisplayed()
    }

    @Test
    fun `Log all is at least 48 dp high, and a day without exercises cannot be logged`() {
        show(state.copy(days = state.days + DayBlock(12, "Rest", emptyList())))

        composeRule.onNodeWithTag(logAllTag(10)).assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag(logAllTag(12)).assertIsNotEnabled()
        composeRule.onNodeWithText("No exercises yet.").assertIsDisplayed()
    }

    @Test
    fun `a tap on Log all and on an exercise report the day and the exercise`() {
        var logged: Long? = null
        var opened: DayExerciseRow? = null
        show(
            state,
            RoutineActions(
                days = DayActions(onLogAll = { logged = it }),
                exercises = ExerciseActions(onExerciseClick = { opened = it }),
            ),
        )

        composeRule.onNodeWithTag(logAllTag(11)).performClick()
        composeRule.onNodeWithText("Barbell Row").performClick()

        assertEquals(11L, logged)
        assertEquals(2L, opened?.id)
    }

    @Test
    fun `supersets are shown with their name and a bar, and said by talkback`() {
        show(state)

        composeRule.onNodeWithTag(supersetHeaderTag(1)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Superset Pull pair, 2 exercises").assertIsDisplayed()
        composeRule.onNodeWithTag(supersetBarTag(2)).assertIsDisplayed()
        composeRule.onNodeWithTag(supersetBarTag(3)).assertIsDisplayed()
        composeRule
            .onNode(hasText("Barbell Row") and hasClickAction())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "In superset Pull pair"))
    }

    @Test
    fun `the title opens the list of routines with the shown one marked, and New routine`() {
        var chosen: Long? = null
        var created = false
        show(
            state,
            RoutineActions(
                routine =
                    RoutineLevelActions(onSelectRoutine = { chosen = it }, onNewRoutine = {
                        created =
                            true
                    }),
            ),
        )

        composeRule.onNode(hasText("Upper Lower") and hasClickAction()).performClick()
        composeRule.onAllNodesWithText("Upper Lower").assertCountEquals(2)
        composeRule
            .onNode(hasText("Upper Lower") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))
            .assertIsSelected()
        composeRule.onNodeWithText("Push Pull Legs").performClick()
        assertEquals(2L, chosen)

        composeRule.onNode(hasText("Upper Lower") and hasClickAction()).performClick()
        composeRule.onNodeWithText("New routine").performClick()
        assertTrue(created)
    }

    @Test
    fun `the overflow holds copy, delete and new routine`() {
        show(state)

        composeRule.onNodeWithContentDescription("More options").performClick()

        composeRule.onNodeWithText("Copy routine").assertIsDisplayed()
        composeRule.onNodeWithText("Delete routine").assertIsDisplayed()
        composeRule.onNodeWithText("New routine").assertIsDisplayed()
    }

    @Test
    fun `with no routine the screen offers to create one`() {
        var created = false
        show(
            RoutineUiState(isLoading = false),
            RoutineActions(routine = RoutineLevelActions(onNewRoutine = { created = true })),
        )

        composeRule.onNodeWithText("No routines yet", substring = true).assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription("Edit routine").assertCountEquals(0)
        composeRule.onNodeWithText("New routine").performClick()

        assertTrue(created)
    }

    @Test
    fun `edit mode is announced, adds the menus, add day and add exercise, and Done leaves it`() {
        var editing: Boolean? = null
        show(
            state.copy(isEditing = true),
            RoutineActions(routine = RoutineLevelActions(onEditingChange = { editing = it })),
        )

        composeRule
            .onNode(hasText("Editing.", substring = true))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
        composeRule.onNodeWithText("Edit name and notes").assertIsDisplayed()
        composeRule.onNodeWithText("Add day").assertIsDisplayed()
        composeRule.onAllNodesWithText("Add exercise").assertCountEquals(2)
        composeRule.onAllNodesWithText("Log all").assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Options for Upper").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Options for Barbell Squat").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Done editing").performClick()
        assertEquals(false, editing)
    }

    @Test
    fun `edit mode offers every move to talkback as custom actions`() {
        val moves = mutableListOf<String>()
        show(
            state.copy(isEditing = true),
            RoutineActions(
                days = DayActions(onMoveDay = { id, by -> moves += "day $id $by" }),
                exercises = ExerciseActions(onMove = { day, id, by -> moves += "exercise $day $id $by" }),
            ),
        )

        fun actionsOf(tag: String) =
            composeRule
                .onNodeWithTag(tag, useUnmergedTree = true)
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]

        // The first day can only move down, the last only up.
        assertEquals(listOf("Move Upper down"), actionsOf(dayHeaderTag(10)).map { it.label })
        assertEquals(listOf("Move Lower up"), actionsOf(dayHeaderTag(11)).map { it.label })
        // An exercise in the middle can move either way; the first only down.
        assertEquals(
            listOf("Move Barbell Row up", "Move Barbell Row down"),
            actionsOf(exerciseRowTag(2)).map { it.label },
        )
        assertEquals(listOf("Move Barbell Bench Press down"), actionsOf(exerciseRowTag(1)).map { it.label })

        actionsOf(dayHeaderTag(10)).single().action()
        actionsOf(exerciseRowTag(2)).first().action()
        assertEquals(listOf("day 10 1", "exercise 10 2 -1"), moves)
    }

    @Test
    fun `in edit mode a tap opens the predefined sets, and the exercise menu moves, supersets or removes`() {
        var sets: Long? = null
        var moving: Long? = null
        var selecting: Long? = null
        var removed: Long? = null
        show(
            state.copy(isEditing = true),
            RoutineActions(
                exercises =
                    ExerciseActions(
                        onSetsClick = { sets = it },
                        onMoveClick = { moving = it },
                        onSelectClick = { selecting = it },
                        onRemove = { removed = it },
                    ),
            ),
        )

        composeRule.onNodeWithText("Barbell Bench Press").performClick()
        assertEquals(1L, sets)

        composeRule.onNodeWithContentDescription("Options for Barbell Bench Press").performClick()
        composeRule.onNodeWithText("Move to another day").performClick()
        composeRule.onNodeWithContentDescription("Options for Barbell Bench Press").performClick()
        composeRule.onNodeWithText("Superset").performClick()
        composeRule.onNodeWithContentDescription("Options for Barbell Bench Press").performClick()
        composeRule.onNodeWithText("Remove").performClick()

        assertEquals(1L, moving)
        assertEquals(1L, selecting)
        assertEquals(1L, removed)
    }

    @Test
    fun `the day's menu offers copying to another routine only when there is one`() {
        var copying: Long? = null
        var shown by mutableStateOf(state.copy(isEditing = true))
        composeRule.setContent {
            SetsmithTheme { RoutineScreen(shown, RoutineActions(days = DayActions(onCopyDay = { copying = it }))) }
        }

        composeRule.onNodeWithContentDescription("Options for Lower").performClick()
        composeRule.onNodeWithText("Copy to another routine").performClick()
        assertEquals(11L, copying)

        shown = shown.copy(routines = shown.routines.filter { it.isCurrent })
        composeRule.onNodeWithContentDescription("Options for Lower").performClick()
        composeRule.onNodeWithText("Rename day").assertIsDisplayed()
        composeRule.onNodeWithText("Delete day").assertIsDisplayed()
        composeRule.onAllNodesWithText("Copy to another routine").assertCountEquals(0)
    }

    @Test
    fun `the list to copy a day to scrolls to the last of many routines with long names`() {
        val long = "A routine with a name that is far too long for one line of a dialog, number"
        val many = (2L..30L).map { RoutineChoice(it, "$long $it", false) }
        var chosen: Long? = null
        show(
            state.copy(isEditing = true, copyingDayId = 10, routines = state.routines.take(1) + many),
            RoutineActions(days = DayActions(onCopyDayTo = { chosen = it })),
        )

        composeRule.onNodeWithText("Copy Upper to").assertIsDisplayed()
        composeRule.onNodeWithText("$long 2").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("$long 30").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").assertIsDisplayed()
        composeRule.onNodeWithText("$long 30").performClick()
        assertEquals(30L, chosen)
    }

    @Test
    fun `a copy that found the day or the routine gone is told in a snackbar, once`() {
        var told = 0
        composeRule.mainClock.autoAdvance = false
        show(
            state.copy(isEditing = true, dayCopy = DayCopyUi.Failed),
            RoutineActions(days = DayActions(onDayCopyShown = { told++ })),
        )
        composeRule.mainClock.advanceTimeBy(1_000)

        composeRule
            .onNodeWithText("The day or the routine no longer exists. Nothing was copied.")
            .assertIsDisplayed()
        assertEquals(0, told)
        composeRule.mainClock.advanceTimeBy(10_000)
        assertEquals(1, told)
    }

    @Test
    fun `the touch targets of edit mode are 48 dp`() {
        show(state.copy(isEditing = true))

        composeRule.onNodeWithTag(exerciseMenuTag(1), useUnmergedTree = true).assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag(exerciseRowTag(1), useUnmergedTree = true).assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag(dayHeaderTag(10), useUnmergedTree = true).assertHeightIsAtLeast(48.dp)
    }
}
