package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryOrdering
import kotlinx.coroutines.flow.first

/**
 * Drag to reorder rows of a lazy list whose items are keyed by their ids. The dragged row follows the finger
 * ([offset] from its current slot) and swaps places with its neighbour once it passes the neighbour's middle.
 * Near the top or bottom edge the list scrolls ([scrollWhileDragging]), so a row can be moved past the part
 * of the list on screen.
 *
 * Only category management drags rows so far, so this lives in its feature; once a second feature needs it,
 * it belongs in `:core:ui`.
 */
@Stable
internal class DragReorderState(
    private val listState: LazyListState,
) {
    /** The order while a row is dragged, and after the drop until the stored order arrives. */
    private var draggedOrder by mutableStateOf<List<Long>?>(null)

    var draggedId by mutableStateOf<Long?>(null)
        private set

    var offset by mutableFloatStateOf(0f)
        private set

    /** The ids to show: the dragged order during and just after a drag, otherwise the stored [ids]. */
    fun shown(ids: List<Long>): List<Long> = draggedOrder ?: ids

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
                listState.layoutInfo.visibleItemsInfo
                    .firstOrNull()
                    ?.key
            if (firstVisible == id || firstVisible == order[index + by]) {
                listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
            }
            offset -= by * size
            draggedOrder = CategoryOrdering.move(order, index, index + by)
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
        val info = listState.layoutInfo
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
        listState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.key == id }
            ?.size
}
