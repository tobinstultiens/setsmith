package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The "Log all" colours and the press-and-hold drag of an exercise, which the device check found broken. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xxhdpi")
@RunWith(RobolectricTestRunner::class)
class RoutineDragAndColourTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun row(id: Long) = DayExerciseRow(id, id, "Exercise $id", "Chest", 0xFFE53935.toInt(), 3)

    private val state =
        RoutineUiState(
            isLoading = false,
            routines = listOf(RoutineChoice(1, "Upper Lower", true)),
            routineId = 1,
            name = "Upper Lower",
            days = listOf(DayBlock(10, "Upper", (1L..4L).map(::row))),
        )

    private fun show(
        themeMode: ThemeMode,
        state: RoutineUiState,
        actions: RoutineActions = RoutineActions(),
    ) = composeRule.setContent { SetsmithTheme(themeMode) { RoutineScreen(state, actions) } }

    private fun checkContainerColour(mode: ThemeMode) {
        var container = Color.Unspecified
        composeRule.setContent {
            SetsmithTheme(mode) {
                container = MaterialTheme.colorScheme.primaryContainer
                RoutineScreen(state, RoutineActions())
            }
        }

        val image = composeRule.onNodeWithTag(logAllTag(10)).captureToImage().toPixelMap()
        // The middle of the button's left end, inside the rounded corners and clear of the text.
        val pixel = image[image.width / 12, image.height / 2]
        assertEquals(container, pixel)
    }

    @Test
    fun `Log all is drawn in the theme's primaryContainer in light`() = checkContainerColour(ThemeMode.LIGHT)

    @Test
    fun `Log all is drawn in the theme's primaryContainer in dark`() = checkContainerColour(ThemeMode.DARK)

    @Test
    fun `one press and hold drags an exercise past two neighbours and goes on after the first swap`() {
        val reordered = mutableListOf<List<Long>>()
        show(
            ThemeMode.LIGHT,
            state.copy(isEditing = true),
            RoutineActions(exercises = ExerciseActions(onReorder = { _, ids -> reordered += ids })),
        )
        val first = composeRule.onNodeWithTag(exerciseRowTag(1), useUnmergedTree = true)
        val rowHeight =
            composeRule
                .onNodeWithTag(exerciseRowTag(2), useUnmergedTree = true)
                .fetchSemanticsNode()
                .boundsInRoot.height

        first.performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 200)
            moveBy(Offset(0f, viewConfiguration.touchSlop))
        }
        // 1.8 rows down: past the middle of the second row (a swap) and then of the third (a second swap). The
        // screen is recomposed between the moves, as on a device, where the first swap re-lays out the rows.
        repeat(18) {
            first.performTouchInput { moveBy(Offset(0f, rowHeight / 10)) }
            composeRule.waitForIdle()
        }
        first.performTouchInput { up() }
        composeRule.waitForIdle()

        // One write, with the row two places down: the gesture was not cancelled by the first swap.
        assertEquals(listOf(listOf(2L, 3L, 1L, 4L)), reordered)
    }
}
