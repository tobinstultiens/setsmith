package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryContents
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveCategoryResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveCategoryUseCase
import io.github.tobinstultiens.setsmith.navigation.CategoryEditorKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The category being created or changed.
 *
 * [nameError] is the error to show under the name field: a taken name as soon as it is typed, an empty name once
 * the field has been edited. [colors] are the colours offered: the palette, preceded by the category's current
 * colour when that is not in the palette. [deletion] is set while the delete confirmation is open.
 * [isFinished] turns true once the category is saved or deleted; the screen then closes.
 */
data class CategoryEditorUiState(
    val isLoading: Boolean = true,
    val isNew: Boolean = true,
    val storedName: String = "",
    val name: String = "",
    val color: Int = 0,
    val colors: List<Int> = CategoryRules.palette,
    val nameError: CategoryNameError? = null,
    val canSave: Boolean = false,
    val deletion: PendingDeletion? = null,
    val isFinished: Boolean = false,
)

/**
 * What deleting the category removes, as counted when the confirmation opened. [countsChanged] is true when a
 * confirmed delete found other numbers and the user has to confirm the new ones.
 */
data class PendingDeletion(
    val contents: CategoryContents,
    val countsChanged: Boolean,
)

/**
 * Creates a category or renames, recolours and deletes one. The draft (name, colour, whether the name was edited)
 * and an open delete confirmation are kept in the [SavedStateHandle], so they survive rotation and the app being
 * killed. The rules are [CategoryRules]: the name is checked against the stored categories as it is typed, and
 * [SaveCategoryUseCase] checks it again when it writes.
 */
@HiltViewModel(assistedFactory = CategoryEditorViewModel.Factory::class)
class CategoryEditorViewModel
    @AssistedInject
    constructor(
        @Assisted private val key: CategoryEditorKey,
        private val categories: CategoryRepository,
        private val saveCategory: SaveCategoryUseCase,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private val isNew = key.categoryId == CategoryEditorKey.NEW_CATEGORY
        private var writing: Job? = null

        private data class Draft(
            val name: String?,
            val color: Int?,
            val nameEdited: Boolean,
            val deletion: PendingDeletion?,
            val isFinished: Boolean,
        )

        private val draft: Flow<Draft> =
            combine(
                savedState.getStateFlow<String?>(KEY_NAME, null),
                savedState.getStateFlow<Int?>(KEY_COLOR, null),
                savedState.getStateFlow(KEY_NAME_EDITED, false),
                combine(
                    savedState.getStateFlow<IntArray?>(KEY_DELETION, null),
                    savedState.getStateFlow(KEY_DELETION_CHANGED, false),
                ) { counts, changed -> counts?.let { PendingDeletion(it.toContents(), changed) } },
                savedState.getStateFlow(KEY_FINISHED, false),
                ::Draft,
            )

        val uiState: StateFlow<CategoryEditorUiState> =
            combine(categories.observeCategories(), draft) { all, draft ->
                val stored = all.firstOrNull { it.id == key.categoryId }
                val name = draft.name
                val color = draft.color
                if (name == null || color == null) {
                    CategoryEditorUiState(isNew = isNew, isFinished = draft.isFinished)
                } else {
                    val error = CategoryRules.nameError(name, key.categoryId, all)
                    val ownColor = stored?.color
                    CategoryEditorUiState(
                        isLoading = false,
                        isNew = isNew,
                        storedName = stored?.name.orEmpty(),
                        name = name,
                        color = color,
                        colors =
                            if (ownColor != null && ownColor !in CategoryRules.palette) {
                                listOf(ownColor) + CategoryRules.palette
                            } else {
                                CategoryRules.palette
                            },
                        nameError = error.takeIf { it == CategoryNameError.TAKEN || draft.nameEdited },
                        canSave = error == null && (isNew || stored != null),
                        deletion = draft.deletion,
                        isFinished = draft.isFinished,
                    )
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoryEditorUiState(isNew = isNew))

        init {
            // Not `contains`: getStateFlow above registers the key with its null default.
            if (savedState.get<String>(KEY_NAME) == null) viewModelScope.launch { startDraft() }
        }

        private suspend fun startDraft() {
            val all = categories.observeCategories().first()
            if (isNew) {
                savedState[KEY_COLOR] = CategoryRules.suggestedColor(all.map { it.color })
                savedState[KEY_NAME] = ""
                return
            }
            val stored = all.firstOrNull { it.id == key.categoryId }
            if (stored == null) {
                // Deleted meanwhile (a stale back stack): there is nothing to edit.
                savedState[KEY_FINISHED] = true
                return
            }
            savedState[KEY_COLOR] = stored.color
            // Written last: its presence marks the draft as started.
            savedState[KEY_NAME] = stored.name
        }

        fun onNameChange(name: String) {
            if (savedState.get<String>(KEY_NAME) == null || name == savedState.get<String>(KEY_NAME)) return
            savedState[KEY_NAME] = name
            savedState[KEY_NAME_EDITED] = true
        }

        fun onColorChange(color: Int) {
            if (savedState.get<String>(KEY_NAME) == null) return
            savedState[KEY_COLOR] = color
        }

        /** Stores the category and finishes; a name that is not accepted is shown as the field's error instead. */
        fun save() {
            write {
                val name = savedState.get<String>(KEY_NAME) ?: return@write
                val color = savedState.get<Int>(KEY_COLOR) ?: return@write
                when (saveCategory(key.categoryId, name, color)) {
                    is SaveCategoryResult.Saved, SaveCategoryResult.NotFound -> savedState[KEY_FINISHED] = true
                    is SaveCategoryResult.InvalidName -> savedState[KEY_NAME_EDITED] = true
                    SaveCategoryResult.InvalidColor -> Unit
                }
            }
        }

        /** Counts what deleting the category removes and opens the confirmation with those numbers. */
        fun requestDelete() {
            if (isNew) return
            write {
                val contents = categories.getCategoryContents(key.categoryId)
                if (contents == null) {
                    savedState[KEY_FINISHED] = true
                } else {
                    showDeletion(contents, countsChanged = false)
                }
            }
        }

        /**
         * Deletes the category with exactly the exercises and sets the confirmation showed. If they changed
         * meanwhile, nothing is deleted and the confirmation shows the new numbers instead.
         */
        fun confirmDelete() {
            val shown = currentDeletion() ?: return
            write {
                when (val result = categories.deleteCategory(key.categoryId, shown.contents)) {
                    is CategoryDeletion.Deleted, CategoryDeletion.NotFound -> {
                        dismissDelete()
                        savedState[KEY_FINISHED] = true
                    }

                    is CategoryDeletion.Changed -> {
                        showDeletion(result.current, countsChanged = true)
                    }
                }
            }
        }

        fun dismissDelete() {
            savedState[KEY_DELETION] = null
            savedState[KEY_DELETION_CHANGED] = false
        }

        private fun showDeletion(
            contents: CategoryContents,
            countsChanged: Boolean,
        ) {
            savedState[KEY_DELETION_CHANGED] = countsChanged
            savedState[KEY_DELETION] = intArrayOf(contents.exerciseCount, contents.setCount, contents.goalCount)
        }

        private fun currentDeletion(): PendingDeletion? =
            savedState.get<IntArray>(KEY_DELETION)?.let {
                PendingDeletion(it.toContents(), savedState.get<Boolean>(KEY_DELETION_CHANGED) == true)
            }

        /** Runs one write at a time and none after finishing, so a double tap cannot save or delete twice. */
        private fun write(block: suspend () -> Unit) {
            if (writing?.isActive == true || savedState.get<Boolean>(KEY_FINISHED) == true) return
            writing = viewModelScope.launch { block() }
        }

        @AssistedFactory
        interface Factory {
            fun create(key: CategoryEditorKey): CategoryEditorViewModel
        }

        private companion object {
            const val KEY_NAME = "name"
            const val KEY_COLOR = "color"
            const val KEY_NAME_EDITED = "nameEdited"
            const val KEY_DELETION = "deletion"
            const val KEY_DELETION_CHANGED = "deletionChanged"
            const val KEY_FINISHED = "finished"
        }
    }

/** The contents the saved counts are of: exercises, sets and goals (an older saved state has no goal count). */
private fun IntArray.toContents() = CategoryContents(this[0], this[1], getOrElse(2) { 0 })
