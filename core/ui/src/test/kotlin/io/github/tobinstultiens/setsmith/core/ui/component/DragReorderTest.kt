package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToLog
import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The shared drag-to-reorder component on a plain list: what the category list, a routine's days and a routine day's
 * exercises all rely on. The stored order is a list the drop writes to, as a repository would.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class DragReorderTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val stored = mutableStateListOf<Long>()
    private val writes = mutableListOf<List<Long>>()

    private fun handle(id: Long) = composeRule.onNodeWithTag("handle-$id", useUnmergedTree = true)

    private fun setContent(count: Int) {
        stored.addAll((1L..count.toLong()))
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
                val shown = reorder.shownIds(ids)
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    // A row that is not reordered above the others, as the category list has.
                    item(key = "header") { Text("Header") }
                    items(shown, key = { it }) { id ->
                        Column(
                            Modifier
                                .reorderableItem(reorder, id)
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.background),
                        ) {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = Spacing.MinTouchTarget)
                                        .semantics(mergeDescendants = true) {}
                                        .moveActions("Move $id up", "Move $id down", shown.indexOf(id), shown.size) {
                                            val from = stored.indexOf(id)
                                            val order = ListOrdering.move(stored.toList(), from, from + it)
                                            writes += order
                                            stored.clear()
                                            stored.addAll(order)
                                        },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Row $id", modifier = Modifier.weight(1f))
                                DragHandle(reorder, id, Modifier.testTag("handle-$id"))
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `dragging a row past two others stores the new order in one write`() {
        setContent(count = 4)

        // Two rows down: past the middles of rows 2 and 3, short of row 4's.
        handle(1).performTouchInput {
            down(center)
            val step = (2 * height + viewConfiguration.touchSlop) / 20
            repeat(20) { moveBy(Offset(0f, step)) }
            up()
        }
        composeRule.waitForIdle()

        assertEquals(listOf(listOf(2L, 3L, 1L, 4L)), writes)
        assertEquals(listOf(2L, 3L, 1L, 4L), stored.toList())
    }

    @Test
    fun `a row dropped where it was writes nothing`() {
        setContent(count = 3)

        handle(2).performTouchInput {
            down(center)
            moveBy(Offset(0f, 10f))
            moveBy(Offset(0f, -10f))
            up()
        }
        composeRule.waitForIdle()

        assertEquals(emptyList<List<Long>>(), writes)
        assertEquals(listOf(1L, 2L, 3L), stored.toList())
    }

    @Test
    fun `talkback moves a row up and down, and the ends offer only one way`() {
        setContent(count = 3)

        composeRule.onNodeWithText("Row 3").performCustomAccessibilityActionWithLabel("Move 3 up")
        composeRule.waitForIdle()
        assertEquals(listOf(1L, 3L, 2L), stored.toList())

        composeRule.onNodeWithText("Row 1").performCustomAccessibilityActionWithLabel("Move 1 down")
        composeRule.waitForIdle()
        assertEquals(listOf(3L, 1L, 2L), stored.toList())

        val labels = { text: String ->
            composeRule
                .onNodeWithText(text)
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
                .map { it.label }
        }
        assertEquals(listOf("Move 3 down"), labels("Row 3"))
        assertEquals(listOf("Move 2 up"), labels("Row 2"))
    }

    @Test
    fun `a row held at the top edge scrolls a list longer than the screen and can be dropped first`() {
        setContent(count = 25)
        val list = composeRule.onNode(hasScrollToKeyAction())
        list.performScrollToKey(25L)
        composeRule.onNodeWithText("Row 1").assertDoesNotExist()
        val listTop = list.fetchSemanticsNode().boundsInRoot.top
        val handleTop = handle(25).fetchSemanticsNode().boundsInRoot.top

        handle(25).performTouchInput {
            down(center)
            val step = (listTop + 4f - handleTop - center.y) / 30
            repeat(30) { moveBy(Offset(0f, step)) }
        }
        handle(25).performTouchInput { up() }
        composeRule.waitForIdle()

        assertEquals(listOf(listOf(25L) + (1L..24L)), writes)
    }
}
