package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.navigation.ExerciseEditorKey

/** How exercise management obtains its ViewModels: from Hilt in the app, built from fakes in tests. */
interface ExerciseViewModels {
    @Composable
    fun editor(key: ExerciseEditorKey): ExerciseEditorViewModel
}

/** The app's ViewModels, scoped to their navigation entry. */
object HiltExerciseViewModels : ExerciseViewModels {
    @Composable
    override fun editor(key: ExerciseEditorKey): ExerciseEditorViewModel =
        hiltViewModel<ExerciseEditorViewModel, ExerciseEditorViewModel.Factory> { it.create(key) }
}

/** Exercise management's destinations: the editor of one exercise. */
fun EntryProviderScope<NavKey>.exerciseEntries(
    onBack: () -> Unit,
    viewModels: ExerciseViewModels = HiltExerciseViewModels,
) {
    entry<ExerciseEditorKey> { key -> ExerciseEditorRoute(viewModels.editor(key), onBack) }
}

@Composable
fun ExerciseEditorRoute(
    viewModel: ExerciseEditorViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isFinished) {
        if (state.isFinished) onBack()
    }
    ExerciseEditorScreen(
        state = state,
        actions =
            ExerciseEditorActions(
                onBack = onBack,
                onNameChange = viewModel::onNameChange,
                onNotesChange = viewModel::onNotesChange,
                onCategoryChange = viewModel::onCategoryChange,
                onMeasureToggle = viewModel::onMeasureToggle,
                onEquipmentToggle = viewModel::onEquipmentToggle,
                onWeightUnitChange = viewModel::onWeightUnitChange,
                onSave = viewModel::save,
                onSaveAndNew = viewModel::saveAndNew,
                onConfirmTypeChange = viewModel::confirmTypeChange,
                onDismissTypeChange = viewModel::dismissTypeChange,
                onChooseWeightUnitMode = viewModel::chooseWeightUnitMode,
                onDismissWeightUnitChange = viewModel::dismissWeightUnitChange,
                onDelete = viewModel::requestDelete,
                onConfirmDelete = viewModel::confirmDelete,
                onDismissDelete = viewModel::dismissDelete,
                extras =
                    ExerciseExtrasActions(
                        onLinkChange = viewModel::onLinkChange,
                        onIncrementChange = viewModel::onIncrementChange,
                        onRestChange = viewModel::onRestChange,
                        onDefaultGraphChange = viewModel::onDefaultGraphChange,
                        onFavouriteChange = viewModel::onFavouriteChange,
                        onMoreOptionsChange = viewModel::onMoreOptionsChange,
                    ),
                newCategory =
                    NewCategoryActions(
                        onOpen = viewModel::onNewCategory,
                        onNameChange = viewModel::onNewCategoryNameChange,
                        onColorChange = viewModel::onNewCategoryColorChange,
                        onCreate = viewModel::onNewCategoryCreate,
                        onDismiss = viewModel::onNewCategoryDismiss,
                    ),
            ),
    )
}
