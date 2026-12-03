package io.github.tobinstultiens.setsmith.shared

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Dragging in [WorkoutExerciseOrderList] with supersets (LOG-11): a member moves within its block, the block moves as a
 * whole. The list here stores what it is handed, as the screens do, so the drop is shown in its new order.
 */
@RunWith(RobolectricTestRunner::class)
class WorkoutExerciseOrderListTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val pair = SupersetLabel(id = 7, name = "Pair", color = 0xFF43A047.toInt(), exerciseIds = listOf(1, 2))
    private val names = mapOf(1L to "Squat", 2L to "Curl", 3L to "Bench Press", 4L to "Row")
    private val reorders = mutableListOf<List<Long>>()

    private fun setContent(initial: List<Long>) {
        composeRule.setContent {
            var order by remember { mutableStateOf(initial) }
            SetsmithTheme {
                WorkoutExerciseOrderList(
                    exercises =
                        order.map { id ->
                            val members = order.filter { it in pair.exerciseIds }
                            WorkoutExerciseOrderItem(
                                exerciseId = id,
                                name = names.getValue(id),
                                superset = pair.copy(exerciseIds = members).takeIf { id in pair.exerciseIds },
                            )
                        },
                    onReorder = {
                        reorders += it
                        order = it
                    },
                    onMove = { _, _ -> },
                )
            }
        }
    }

    /**
     * Drags the handle [handle] to where [target] is, in small steps as a finger does, with the screen redrawn after
     * every step: the rows change places under the finger while the drag goes on, as on a device.
     */
    private fun dragTo(
        handle: SemanticsNodeInteraction,
        target: SemanticsNodeInteraction,
    ) {
        val distance = target.fetchSemanticsNode().boundsInRoot.top - handle.fetchSemanticsNode().boundsInRoot.top
        var step = 0f
        handle.performTouchInput {
            down(center)
            val direction = if (distance < 0) -1 else 1
            step = (distance + direction * viewConfiguration.touchSlop) / STEPS
        }
        repeat(STEPS) {
            composeRule.onRoot().performTouchInput { moveBy(Offset(0f, step)) }
            composeRule.mainClock.advanceTimeByFrame()
        }
        composeRule.onRoot().performTouchInput { up() }
        composeRule.waitForIdle()
    }

    private fun top(name: String) =
        composeRule
            .onNodeWithText(name)
            .fetchSemanticsNode()
            .boundsInRoot.top

    @Test
    fun `a member dragged past its neighbour swaps with it, and the drop is stored once`() {
        setContent(listOf(1, 2, 3, 4))

        dragTo(
            composeRule.onNodeWithTag(workoutExerciseDragHandleTag(2), useUnmergedTree = true),
            composeRule.onNodeWithTag(workoutExerciseDragHandleTag(1), useUnmergedTree = true),
        )

        assertEquals(listOf(listOf(2L, 1L, 3L, 4L)), reorders)
        assertEquals(listOf("Curl", "Squat", "Bench Press", "Row"), names.values.sortedBy(::top))
    }

    @Test
    fun `a member dragged out of its block stops at the block's end`() {
        setContent(listOf(1, 2, 3, 4))

        dragTo(
            composeRule.onNodeWithTag(workoutExerciseDragHandleTag(1), useUnmergedTree = true),
            composeRule.onNodeWithTag(workoutExerciseDragHandleTag(4), useUnmergedTree = true),
        )

        assertEquals(listOf(listOf(2L, 1L, 3L, 4L)), reorders)
    }

    @Test
    fun `the block dragged by its header moves with all its members`() {
        setContent(listOf(3, 1, 2, 4))

        dragTo(
            composeRule.onNodeWithTag(supersetDragHandleTag(pair.id), useUnmergedTree = true),
            composeRule.onNodeWithTag(workoutExerciseDragHandleTag(4), useUnmergedTree = true),
        )

        assertEquals(listOf(3L, 4L, 1L, 2L), reorders.last())
    }

    private companion object {
        const val STEPS = 20
    }
}
