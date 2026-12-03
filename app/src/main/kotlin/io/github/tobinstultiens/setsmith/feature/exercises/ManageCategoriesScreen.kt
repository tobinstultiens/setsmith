package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.component.DragHandle
import io.github.tobinstultiens.setsmith.core.ui.component.DragReorderState
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.component.moveActions
import io.github.tobinstultiens.setsmith.core.ui.component.rememberDragReorderState
import io.github.tobinstultiens.setsmith.core.ui.component.reorderableItem
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** Test tag of the drag handle of the category [id]. */
internal fun dragHandleTag(id: Long) = "category-drag-$id"

/** The callbacks of the category list, grouped so the screen's signature stays readable. */
data class ManageCategoriesActions(
    val onBack: () -> Unit,
    val onAdd: () -> Unit,
    val onCategoryClick: (Long) -> Unit,
    val onOrderChange: (CategoryOrder) -> Unit,
    val onReorder: (List<Long>) -> Unit,
    val onMove: (id: Long, by: Int) -> Unit,
)

/**
 * Every category with its colour: tap one to rename, recolour or delete it, add one from the top bar, and choose
 * between alphabetical and custom order. In custom order each row has a handle to drag it by; TalkBack offers
 * "move up" and "move down" instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageCategoriesScreen(
    state: ManageCategoriesUiState,
    actions: ManageCategoriesActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.categories_title)) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(onClick = actions.onAdd) {
                        Icon(SetsmithIcons.Add, contentDescription = stringResource(R.string.categories_add))
                    }
                },
            )
        },
    ) { padding ->
        if (!state.isLoading) CategoryList(state, actions, Modifier.padding(padding))
    }
}

@Composable
private fun CategoryList(
    state: ManageCategoriesUiState,
    actions: ManageCategoriesActions,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val storedIds = state.categories.map { it.id }
    val reorder = rememberDragReorderState(listState, storedIds, actions.onReorder)
    val rowsById = state.categories.associateBy { it.id }
    val rows = reorder.shownIds(storedIds).mapNotNull { rowsById[it] }

    LazyColumn(state = listState, modifier = modifier.fillMaxSize()) {
        orderChoices(state.order, actions.onOrderChange)
        if (rows.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = stringResource(R.string.categories_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(Spacing.Lg),
                )
            }
        }
        items(rows, key = { it.id }) { row ->
            CategoryItem(
                row = row,
                index = rows.indexOf(row),
                count = rows.size,
                canReorder = state.canReorder,
                actions = actions,
                reorder = reorder,
                modifier = Modifier.reorderableItem(reorder, row.id),
            )
        }
    }
}

/** The header and the two choices of how categories are ordered. */
private fun LazyListScope.orderChoices(
    order: CategoryOrder,
    onOrderChange: (CategoryOrder) -> Unit,
) {
    item(key = "order-header") { SectionHeader(stringResource(R.string.categories_order)) }
    item(key = "order-alphabetical") {
        OrderChoice(R.string.categories_order_alphabetical, order == CategoryOrder.ALPHABETICAL) {
            onOrderChange(CategoryOrder.ALPHABETICAL)
        }
    }
    item(key = "order-manual") {
        OrderChoice(R.string.categories_order_manual, order == CategoryOrder.MANUAL) {
            onOrderChange(CategoryOrder.MANUAL)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun OrderChoice(
    label: Int,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.MinTouchTarget)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
                .padding(horizontal = Spacing.Lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun CategoryItem(
    row: ManagedCategoryRow,
    index: Int,
    count: Int,
    canReorder: Boolean,
    actions: ManageCategoriesActions,
    reorder: DragReorderState,
    modifier: Modifier,
) {
    val moveUp = stringResource(R.string.categories_move_up, row.name)
    val moveDown = stringResource(R.string.categories_move_down, row.name)
    // The row's own background, so a dragged row hides the rows it passes over.
    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.MinTouchTarget)
                    .clickable(role = Role.Button) { actions.onCategoryClick(row.id) }
                    .then(
                        if (canReorder) {
                            Modifier.moveActions(moveUp, moveDown, index, count) { actions.onMove(row.id, it) }
                        } else {
                            Modifier
                        },
                    ).padding(start = Spacing.Lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            CategoryMarker(color = Color(row.color))
            Text(row.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            // Dragging needs a finger; TalkBack users move rows with the custom actions above.
            if (canReorder) DragHandle(reorder, row.id, Modifier.testTag(dragHandleTag(row.id)))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@PreviewLightDark
@Composable
private fun ManageCategoriesScreenPreview() {
    SetsmithTheme {
        ManageCategoriesScreen(
            state =
                ManageCategoriesUiState(
                    isLoading = false,
                    order = CategoryOrder.MANUAL,
                    categories =
                        listOf(
                            ManagedCategoryRow(1, "Legs", 0xFF6D4C41.toInt()),
                            ManagedCategoryRow(2, "Abs", 0xFFF9A825.toInt()),
                            ManagedCategoryRow(3, "Chest", 0xFFE53935.toInt()),
                        ),
                ),
            actions = ManageCategoriesActions({}, {}, {}, {}, {}, { _, _ -> }),
        )
    }
}
