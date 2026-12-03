package io.github.tobinstultiens.setsmith.shared

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.zIndex
import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * Dragging the members of one superset within its block (LOG-11): the dragged row follows the finger and swaps
 * places with its neighbour once it passes the neighbour's middle, but never leaves the block: at the block's first
 * or last place it stops. On the drop the new order of the members is handed over once, and shown until the stored
 * order arrives. The block itself is dragged as one item of the list by its header (see [WorkoutExerciseOrderList]).
 */
@Stable
internal class MemberDragState {
    private var draggedOrder by mutableStateOf<List<Long>?>(null)
    private val heights = mutableMapOf<Long, Int>()

    internal var storedIds: List<Long> = emptyList()
    internal var onReorder: (List<Long>) -> Unit = {}

    var draggedId by mutableStateOf<Long?>(null)
        private set

    var offset by mutableFloatStateOf(0f)
        private set

    /** The members in the order to show: the dragged order during and just after a drag, else [stored]. */
    fun shownIds(stored: List<Long>): List<Long> {
        val storedSet = stored.toSet()
        return draggedOrder?.filter { it in storedSet }?.takeIf { it.size == stored.size } ?: stored
    }

    fun onStoredOrder() {
        if (draggedId == null) draggedOrder = null
    }

    fun onMeasured(
        id: Long,
        height: Int,
    ) {
        heights[id] = height
    }

    fun start(id: Long) {
        draggedOrder = shownIds(storedIds)
        draggedId = id
        offset = 0f
    }

    fun dragBy(delta: Float) {
        val id = draggedId ?: return
        offset += delta
        while (swap(id)) continue
    }

    private fun swap(id: Long): Boolean {
        val order = draggedOrder.orEmpty()
        val index = order.indexOf(id)
        val next = order.getOrNull(index + 1)?.let { heights[it] }
        val previous = order.getOrNull(index - 1)?.let { heights[it] }
        val step =
            when {
                next != null && offset > next / 2f -> 1 to next
                previous != null && offset < -previous / 2f -> -1 to previous
                else -> null
            }
        if (step != null) {
            val (by, size) = step
            offset -= by * size
            draggedOrder = ListOrdering.move(order, index, index + by)
        }
        return step != null
    }

    fun end() {
        draggedId = null
        offset = 0f
        val order = draggedOrder
        if (order == null || order == storedIds) {
            draggedOrder = null
        } else {
            onReorder(order)
        }
    }

    fun cancel() {
        draggedId = null
        offset = 0f
        draggedOrder = null
    }
}

/** A [MemberDragState] for the members [storedIds] of one superset; a drop that changes their order calls [onReorder]. */
@Composable
internal fun rememberMemberDragState(
    storedIds: List<Long>,
    onReorder: (List<Long>) -> Unit,
): MemberDragState {
    val state = remember { MemberDragState() }
    SideEffect {
        state.storedIds = storedIds
        state.onReorder = onReorder
    }
    LaunchedEffect(storedIds) { state.onStoredOrder() }
    return state
}

/** Draws the member [id] above the others and under the finger while it is dragged, and measures it. */
internal fun Modifier.draggableMember(
    state: MemberDragState,
    id: Long,
): Modifier {
    val isDragged = id == state.draggedId
    return onSizeChanged { state.onMeasured(id, it.height) }
        .zIndex(if (isDragged) 1f else 0f)
        .graphicsLayer { translationY = if (isDragged) state.offset else 0f }
}

/** The handle a member is dragged by within its superset; not announced (TalkBack moves it with its actions). */
@Composable
internal fun MemberDragHandle(
    state: MemberDragState,
    id: Long,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .pointerInput(id) {
                    detectVerticalDragGestures(
                        onDragStart = { state.start(id) },
                        onDragEnd = { state.end() },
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
