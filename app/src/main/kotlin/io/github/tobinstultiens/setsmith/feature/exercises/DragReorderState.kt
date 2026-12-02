package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryOrdering

/**
 * Drag to reorder rows of a lazy list whose items are keyed by their ids. The dragged row follows the finger
 * ([offset] from its current slot) and swaps places with its neighbour once it passes the neighbour's middle.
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
            offset -= by * size
            draggedOrder = CategoryOrdering.move(order, index, index + by)
        }
        return by != 0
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
