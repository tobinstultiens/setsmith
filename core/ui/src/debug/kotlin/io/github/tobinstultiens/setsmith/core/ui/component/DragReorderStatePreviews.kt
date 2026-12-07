package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import kotlinx.coroutines.flow.first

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
