package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Rows without a drag handle, dragged by pressing and holding them ([dragAfterLongPress]). */
@RunWith(RobolectricTestRunner::class)
class DragAfterLongPressTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val stored = mutableStateListOf(1L, 2L, 3L, 4L)
    private val writes = mutableListOf<List<Long>>()
    private val taps = mutableListOf<Long>()

    @Test
    fun `a pressed and held row follows the finger and the drop stores the order in one write`() {
        setContent()

        composeRule.onNodeWithText("Row 1").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            val step = (2 * height + viewConfiguration.touchSlop) / 20
            repeat(20) { moveBy(Offset(0f, step)) }
            up()
        }
        composeRule.waitForIdle()

        assertEquals(listOf(listOf(2L, 3L, 1L, 4L)), writes)
        assertEquals("a drag is not a tap", emptyList<Long>(), taps)
    }

    @Test
    fun `moving before the long press is not a drag, and a tap still taps`() {
        setContent()

        composeRule.onNodeWithText("Row 1").performTouchInput {
            down(center)
            moveBy(Offset(0f, 2 * height.toFloat()))
            up()
        }
        composeRule.onNodeWithText("Row 2").performClick()
        composeRule.waitForIdle()

        assertEquals(emptyList<List<Long>>(), writes)
        assertEquals(listOf(2L), taps)
    }

    private fun setContent() {
        composeRule.setContent {
            SetsmithTheme {
                val listState = rememberLazyListState()
                val ids = stored.toList()
                val reorder =
                    rememberDragReorderState(listState, ids) { order ->
                        writes += order
                        stored.clear()
                        stored.addAll(order)
                    }
                LazyColumn(state = listState) {
                    items(reorder.shownIds(ids), key = { it }) { id ->
                        Text(
                            "Row $id",
                            modifier =
                                Modifier
                                    .reorderableItem(reorder, id)
                                    .fillMaxWidth()
                                    .heightIn(min = Spacing.MinTouchTarget)
                                    .clickable { taps += id }
                                    .dragAfterLongPress(reorder, id),
                        )
                    }
                }
            }
        }
    }
}
