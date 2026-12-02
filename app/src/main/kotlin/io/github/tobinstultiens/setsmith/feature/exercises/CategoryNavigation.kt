package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.navigation.CategoryEditorKey
import io.github.tobinstultiens.setsmith.navigation.ManageCategoriesKey

/** How category management obtains its ViewModels: from Hilt in the app, built from fakes in tests. */
interface CategoryViewModels {
    @Composable
    fun manage(): ManageCategoriesViewModel

    @Composable
    fun editor(key: CategoryEditorKey): CategoryEditorViewModel
}

/** The app's ViewModels, scoped to their navigation entry. */
object HiltCategoryViewModels : CategoryViewModels {
    @Composable
    override fun manage(): ManageCategoriesViewModel = hiltViewModel()

    @Composable
    override fun editor(key: CategoryEditorKey): CategoryEditorViewModel =
        hiltViewModel<CategoryEditorViewModel, CategoryEditorViewModel.Factory> { it.create(key) }
}

/** Category management's destinations: the category list and the editor of one category. */
fun EntryProviderScope<NavKey>.categoryEntries(
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
    viewModels: CategoryViewModels = HiltCategoryViewModels,
) {
    entry<ManageCategoriesKey> { ManageCategoriesRoute(viewModels.manage(), onNavigate, onBack) }
    entry<CategoryEditorKey> { key -> CategoryEditorRoute(viewModels.editor(key), onBack) }
}

@Composable
fun ManageCategoriesRoute(
    viewModel: ManageCategoriesViewModel,
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ManageCategoriesScreen(
        state = state,
        actions =
            ManageCategoriesActions(
                onBack = onBack,
                onAdd = { onNavigate(CategoryEditorKey()) },
                onCategoryClick = { onNavigate(CategoryEditorKey(it)) },
                onOrderChange = viewModel::onOrderChange,
                onReorder = viewModel::onReorder,
                onMove = viewModel::onMove,
            ),
    )
}

@Composable
fun CategoryEditorRoute(
    viewModel: CategoryEditorViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isFinished) {
        if (state.isFinished) onBack()
    }
    CategoryEditorScreen(
        state = state,
        actions =
            CategoryEditorActions(
                onBack = onBack,
                onNameChange = viewModel::onNameChange,
                onColorChange = viewModel::onColorChange,
                onSave = viewModel::save,
                onDelete = viewModel::requestDelete,
                onConfirmDelete = viewModel::confirmDelete,
                onDismissDelete = viewModel::dismissDelete,
            ),
    )
}
