package io.github.tobinstultiens.setsmith.shared

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * Drops in the tick lists of "Copy workout" and "Share workout" (EFF-03): a drop sits under its set with an arrow and
 * the set's number for TalkBack, has no box of its own (its set's box ticks it), and in the copy list a tap on it
 * opens its editor like a set's.
 */
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class WorkoutTickListDropTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val day = LocalDate.of(2026, 12, 6)
    private val ticks = mutableListOf<Pair<Long, Boolean>>()
    private val opened = mutableListOf<Long>()

    private fun set(
        id: Long,
        weightKg: Double,
        reps: Int,
        parent: Long? = null,
    ) = WorkoutSet(
        id = id,
        exerciseId = 1,
        date = day,
        weightKg = weightKg,
        reps = reps,
        parentSetId = parent,
        setType = if (parent == null) SetType.NORMAL else SetType.DROP,
    )

    private val exercise =
        TickExerciseUi(
            exerciseId = 1,
            name = "Bench Press",
            type = ExerciseType.WEIGHT_AND_REPS,
            weightUnits = UnitSystem.METRIC,
            sets =
                listOf(
                    TickSetUi(1, 1, set(1, 60.0, 8), isTicked = true),
                    TickSetUi(3, 1, set(3, 42.5, 10, parent = 1), isTicked = true, isDrop = true),
                    TickSetUi(2, 2, set(2, 60.0, 7), isTicked = false),
                ),
        )

    private fun show(
        onSetClick: ((Long) -> Unit)? = null,
        exercises: List<TickExerciseUi> = listOf(exercise),
    ) {
        composeRule.setContent {
            SetsmithTheme {
                WorkoutTickList(
                    exercises = exercises,
                    actions =
                        TickListActions(
                            onSetTickChange = { id, ticked -> ticks += id to ticked },
                            onExerciseTickToggle = {},
                            setDescription = { "Copy set $it" },
                            exerciseDescription = { "Copy $it" },
                            onSetClick = onSetClick,
                        ),
                    showEffort = true,
                )
            }
        }
    }

    private fun SemanticsNodeInteraction.top() = getUnclippedBoundsInRoot().top

    @Test
    fun `in the share list a drop sits under its set with an arrow and no box of its own`() {
        show()
        val drop = composeRule.onNodeWithContentDescription("drop of set 1, 42.5 kg, 10 reps")
        drop.assertExists()
        assertTrue(drop.top() > composeRule.onNodeWithContentDescription("Copy set 1, ", substring = true).top())
        assertTrue(drop.top() < composeRule.onNodeWithContentDescription("Copy set 2, ", substring = true).top())
        assertEquals(1, composeRule.onAllNodesWithText("↳", useUnmergedTree = true).fetchSemanticsNodes().size)
        // The exercise's box and one box per set; none for the drop.
        assertEquals(3, composeRule.onAllNodes(isToggleable()).fetchSemanticsNodes().size)

        drop.performClick()
        assertEquals("a tap on a drop ticks nothing", emptyList<Pair<Long, Boolean>>(), ticks)
        composeRule.onNodeWithContentDescription("Copy set 1, ", substring = true).performClick()
        assertEquals(listOf(1L to false), ticks)
    }

    @Test
    fun `in the copy list a drop has no box either, and a tap opens its editor`() {
        show(onSetClick = { opened += it })
        assertEquals(3, composeRule.onAllNodes(isToggleable()).fetchSemanticsNodes().size)
        composeRule.onNodeWithContentDescription("drop of set 1, 42.5 kg, 10 reps").performClick()
        assertEquals(listOf(3L), opened)
    }

    private val withPlan =
        exercise.copy(
            sets =
                exercise.sets +
                    listOf(
                        TickSetUi(4, 3, set(4, 60.0, 8).copy(isPlanned = true), isTicked = false, isTickable = false),
                        TickSetUi(
                            5,
                            3,
                            set(5, 30.0, 8, parent = 4).copy(isPlanned = true, dropPercent = 50),
                            isTicked = false,
                            isDrop = true,
                            isTickable = false,
                        ),
                    ),
        )

    /** A planned drop shows its percentage where a done drop shows the word "drop", as on the Track tab (EFF-04). */
    private fun assertPlannedDropShowsPercent() {
        composeRule.onAllNodesWithText("50%", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onAllNodesWithText("drop", useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun `in the share list a planned drop shows its percentage, a done drop the word drop`() {
        show(exercises = listOf(withPlan))
        assertPlannedDropShowsPercent()
    }

    @Test
    fun `in the copy list a planned drop shows its percentage too`() {
        show(onSetClick = { opened += it }, exercises = listOf(withPlan))
        assertPlannedDropShowsPercent()
    }
}
