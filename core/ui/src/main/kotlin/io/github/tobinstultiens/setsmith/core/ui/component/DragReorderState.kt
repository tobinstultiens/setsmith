package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.zIndex
import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import kotlinx.coroutines.flow.first

/**
 * Drag to reorder the rows of a lazy list whose items are keyed by their ids (the category list, a routine's days, a
 * routine day's exercises). The dragged row follows the finger ([offset] from its current slot) and swaps places with
 * its neighbour once it passes the neighbour's middle. Near the top or bottom edge the list scrolls
 * ([scrollWhileDragging]), so a row can be moved past the part of the list on screen. On the drop the new order is
 * handed over once, to be stored in one write, and stays shown until the stored order arrives.
 *
 * Obtain it with [rememberDragReorderState]; give each row [reorderableItem] and a [DragHandle] (or, for rows without
 * a handle, [dragAfterLongPress]), and offer the same moves to TalkBack with [moveActions].
 */
@Stable
class DragReorderState internal constructor(
    private val listState: LazyListState?,
) {
    /**
     * The measured heights of the rows of a list that is not lazy (rows of a block that sit in a column), reported
     * with [measuredItem]; a lazy list is asked for its sizes instead.
     */
    private val measuredSizes = HashMap<Long, Int>()

    internal fun reportSize(
        id: Long,
        height: Int,
    ) {
        measuredSizes[id] = height
    }

    /** The order while a row is dragged, and after the drop until the stored order arrives. */
    private var draggedOrder by mutableStateOf<List<Long>?>(null)

    /** The stored order and what to do with a new one; updated on every composition. */
    internal var storedIds: List<Long> = emptyList()
    internal var onReorder: (List<Long>) -> Unit = {}

    /** The id of the row being dragged, or null. */
    var draggedId by mutableStateOf<Long?>(null)
        private set

    /** How far the dragged row is drawn from its slot, in pixels. */
    var offset by mutableFloatStateOf(0f)
        private set

    /**
     * The ids to show of the rows in [stored] (the stored order): the dragged order during and just after a drag,
     * without rows deleted since; otherwise [stored].
     */
    fun shownIds(stored: List<Long>): List<Long> {
        val storedSet = stored.toSet()
        return draggedOrder?.filter { it in storedSet } ?: stored
    }

    /** Called when a new stored order arrives: from then on that order is shown. */
    fun onStoredOrder() {
        if (draggedId == null) draggedOrder = null
    }

    fun start(
        id: Long,
        ids: List<Long>,
    ) {
        draggedOrder = ids
        draggedId = id
        offset = 0f
    }

    fun dragBy(delta: Float) {
        val id = draggedId ?: return
        offset += delta
        // Keep swapping while the row has passed more than one neighbour's middle.
        while (swapWithNeighbour(id)) continue
    }

    /** Swaps the dragged row [id] with the neighbour whose middle it passed, if any; true when it did. */
    private fun swapWithNeighbour(id: Long): Boolean {
        val order = draggedOrder ?: return false
        val index = order.indexOf(id)
        val nextSize = order.getOrNull(index + 1)?.let(::sizeOf)
        val previousSize = order.getOrNull(index - 1)?.let(::sizeOf)
        val (by, size) =
            when {
                nextSize != null && offset > nextSize / 2f -> 1 to nextSize
                previousSize != null && offset < -previousSize / 2f -> -1 to previousSize
                else -> 0 to 0
            }
        if (by != 0) {
            // A lazy list keeps its first visible item in place by key. When that item is one of the two that
            // swap, keep the position by index instead, or the list jumps and can take the dragged row off screen.
            val firstVisible =
                listState
                    ?.layoutInfo
                    ?.visibleItemsInfo
                    ?.firstOrNull()
                    ?.key
            if (listState != null && (firstVisible == id || firstVisible == order[index + by])) {
                listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
            }
            offset -= by * size
            draggedOrder = ListOrdering.move(order, index, index + by)
        }
        return by != 0
    }

    /**
     * While a row is dragged, scrolls the list each frame the row is within [edge] pixels of the top or bottom
     * of the list, by up to [maxStep] pixels (more the further into the edge it is), and moves the row by as much
     * so it stays under the finger, swapping it past the rows it passes. Away from the edges, and at an end of
     * the list, it waits without asking for frames. Returns when the drag ends.
     */
    suspend fun scrollWhileDragging(
        edge: Float,
        maxStep: Float,
    ) {
        if (listState == null) return
        while (true) {
            val step = snapshotFlow { draggedId?.let { edgeScroll(edge, maxStep) } }.first { it != 0f } ?: return
            val scrolled = listState.scrollBy(step)
            if (scrolled == 0f) {
                // The list cannot scroll further this way: wait until the row moves, the list is laid out
                // again (the row may have been moved there after this layout), or the row is let go.
                val heldOffset = offset
                val heldLayout = listState.layoutInfo
                snapshotFlow { draggedId == null || offset != heldOffset || listState.layoutInfo !== heldLayout }
                    .first { it }
            } else {
                dragBy(scrolled)
                withFrameNanos { }
            }
        }
    }

    /** How far to scroll this frame: negative near the top, positive near the bottom, else 0. */
    private fun edgeScroll(
        edge: Float,
        maxStep: Float,
    ): Float {
        val info = listState?.layoutInfo ?: return 0f
        val item = info.visibleItemsInfo.firstOrNull { it.key == draggedId } ?: return 0f
        val top = item.offset + offset
        val intoTop = info.viewportStartOffset + edge - top
        val intoBottom = top + item.size - (info.viewportEndOffset - edge)
        return when {
            intoTop > 0 -> -maxStep * (intoTop / edge).coerceAtMost(1f)
            intoBottom > 0 -> maxStep * (intoBottom / edge).coerceAtMost(1f)
            else -> 0f
        }
    }

    /**
     * Ends the drag and returns the new order, which stays shown until the stored order arrives; null when the
     * row was dropped where it was, compared with the [stored] order.
     */
    fun end(stored: List<Long>): List<Long>? {
        draggedId = null
        offset = 0f
        val order = draggedOrder
        if (order == stored) draggedOrder = null
        return order?.takeIf { it != stored }
    }

    fun cancel() {
        draggedId = null
        offset = 0f
        draggedOrder = null
    }

    private fun sizeOf(id: Long): Int? =
        if (listState == null) {
            measuredSizes[id]
        } else {
            listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.key == id }
                ?.size
        }
}

/**
 * A [DragReorderState] for the lazy list [listState] whose reorderable rows are [storedIds] (in the stored order).
 * A drop that changes the order calls [onReorder] once with the new order. While a row is held within
 * [Spacing.MinTouchTarget] of the list's top or bottom edge, the list scrolls by up to [Spacing.Sm] per frame.
 */
@Composable
fun rememberDragReorderState(
    listState: LazyListState,
    storedIds: List<Long>,
    onReorder: (List<Long>) -> Unit,
): DragReorderState {
    val state = remember(listState) { DragReorderState(listState) }
    // Read by the drag gestures, which outlive a recomposition.
    SideEffect {
        state.storedIds = storedIds
        state.onReorder = onReorder
    }
    LaunchedEffect(storedIds) { state.onStoredOrder() }
    val density = LocalDensity.current
    val edge = with(density) { Spacing.MinTouchTarget.toPx() }
    val maxStep = with(density) { Spacing.Sm.toPx() }
    val draggedId = state.draggedId
    LaunchedEffect(draggedId, edge, maxStep) {
        if (draggedId != null) state.scrollWhileDragging(edge, maxStep)
    }
    return state
}

/**
 * A [DragReorderState] for rows that sit in a plain column (the exercises inside one block of a screen that is itself
 * a list), whose heights are reported by [measuredItem]. It does not scroll while a row is dragged.
 */
@Composable
fun rememberColumnReorderState(
    storedIds: List<Long>,
    onReorder: (List<Long>) -> Unit,
): DragReorderState {
    val state = remember { DragReorderState(null) }
    SideEffect {
        state.storedIds = storedIds
        state.onReorder = onReorder
    }
    LaunchedEffect(storedIds) { state.onStoredOrder() }
    return state
}

/** Reports the height of the row [id] of a [rememberColumnReorderState] list, which it needs to swap rows. */
fun Modifier.measuredItem(
    state: DragReorderState,
    id: Long,
): Modifier = onSizeChanged { state.reportSize(id, it.height) }

/** Draws the row [id] above the others and under the finger while it is dragged. */
fun Modifier.reorderableItem(
    state: DragReorderState,
    id: Long,
): Modifier {
    val isDragged = id == state.draggedId
    return zIndex(if (isDragged) 1f else 0f).graphicsLayer { translationY = if (isDragged) state.offset else 0f }
}

/**
 * The handle the row [id] is dragged by: the drag-handle icon in a [Spacing.MinTouchTarget] square. It is not
 * announced; TalkBack users move rows with [moveActions].
 */
@Composable
fun DragHandle(
    state: DragReorderState,
    id: Long,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .pointerInput(id) {
                    detectVerticalDragGestures(
                        onDragStart = { state.start(id, state.shownIds(state.storedIds)) },
                        onDragEnd = { state.end(state.storedIds)?.let(state.onReorder) },
                        onDragCancel = { state.cancel() },
                        onVerticalDrag = { change, amount ->
                            change.consume()
                            state.dragBy(amount)
                        },
                    )
                }.size(Spacing.MinTouchTarget),
        contentAlignment = Alignment.Center,
    ) {
        Icon(SetsmithIcons.DragHandle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Makes the row [id] draggable by pressing and holding it, for a list without drag handles (the Track tab's sets): after
 * the long press (with a vibration) the row follows the finger like one held by a [DragHandle]. A plain tap still
 * reaches the row's own click, and a tap on a button inside the row is not a drag. Give it to the part of the row that
 * is the item (not to its buttons), together with [reorderableItem] on the whole row.
 */
@Composable
fun Modifier.dragAfterLongPress(
    state: DragReorderState,
    id: Long,
): Modifier {
    val haptics = LocalHapticFeedback.current
    return pointerInput(id) {
        detectDragGesturesAfterLongPress(
            onDragStart = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                state.start(id, state.shownIds(state.storedIds))
            },
            onDragEnd = { state.end(state.storedIds)?.let(state.onReorder) },
            onDragCancel = { state.cancel() },
            onDrag = { change, amount ->
                change.consume()
                state.dragBy(amount.y)
            },
        )
    }
}

/**
 * "Move up" and "Move down" as TalkBack actions of the row at [index] of [count] rows, since dragging needs a finger.
 * [onMove] gets -1 (up) or 1 (down). The first row offers no "up" and the last no "down".
 */
fun Modifier.moveActions(
    moveUpLabel: String,
    moveDownLabel: String,
    index: Int,
    count: Int,
    onMove: (by: Int) -> Unit,
): Modifier =
    semantics {
        customActions =
            listOfNotNull(
                CustomAccessibilityAction(moveUpLabel) {
                    onMove(-1)
                    true
                }.takeIf { index > 0 },
                CustomAccessibilityAction(moveDownLabel) {
                    onMove(1)
                    true
                }.takeIf { index < count - 1 },
            )
    }

@PreviewLightDark
@Composable
private fun DragHandlePreview() {
    SetsmithTheme {
        Surface {
            val listState = rememberLazyListState()
            val state = rememberDragReorderState(listState, listOf(1L, 2L), onReorder = {})
            LazyColumn(state = listState) {
                items(listOf(1L to "Day A", 2L to "Day B"), key = { it.first }) { (id, name) ->
                    Row(
                        modifier = Modifier.reorderableItem(state, id).padding(start = Spacing.Lg),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(name, modifier = Modifier.weight(1f))
                        DragHandle(state, id)
                    }
                }
            }
        }
    }
}
