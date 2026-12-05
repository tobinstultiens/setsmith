package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveCategoryUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * The open "New category" dialog of the exercise editor (GAP-05): [nameError] is a taken name as soon as it is
 * typed, an empty name once the field has been edited; [canCreate] is false while the name is not accepted.
 */
data class NewCategoryUi(
    val name: String,
    val color: Int,
    val colors: List<Int> = CategoryRules.palette,
    val nameError: CategoryNameError? = null,
    val canCreate: Boolean = false,
)

/**
 * The draft of the "New category" dialog, kept in the editor's [SavedStateHandle] so it survives rotation and the
 * app being killed. It only holds what was typed; the rules are [CategoryRules] and the category is stored by
 * `SaveCategoryUseCase`, which the ViewModel calls.
 */
internal class NewCategoryDraft(
    private val savedState: SavedStateHandle,
) {
    private data class Fields(
        val isOpen: Boolean,
        val name: String,
        val color: Int?,
        val edited: Boolean,
    )

    private val fields: Flow<Fields> =
        combine(
            savedState.getStateFlow(KEY_OPEN, false),
            savedState.getStateFlow(KEY_NAME, ""),
            savedState.getStateFlow<Int?>(KEY_COLOR, null),
            savedState.getStateFlow(KEY_EDITED, false),
            ::Fields,
        )

    /** The dialog as it is shown given all stored [Category]s, null while it is closed. */
    fun ui(all: Flow<List<Category>>): Flow<NewCategoryUi?> =
        combine(fields, all) { fields, categories ->
            val color = fields.color
            if (!fields.isOpen || color == null) {
                null
            } else {
                val error = CategoryRules.nameError(fields.name, SaveCategoryUseCase.NEW_CATEGORY, categories)
                NewCategoryUi(
                    name = fields.name,
                    color = color,
                    nameError = error.takeIf { it == CategoryNameError.TAKEN || fields.edited },
                    canCreate = error == null,
                )
            }
        }

    val isOpen: Boolean get() = savedState.get<Boolean>(KEY_OPEN) == true

    val name: String get() = savedState.get<String>(KEY_NAME).orEmpty()

    val color: Int? get() = savedState.get<Int>(KEY_COLOR)

    /** Opens the dialog empty, with the colour the category editor offers for a new category. */
    fun open(usedColors: Collection<Int>) {
        savedState[KEY_NAME] = ""
        savedState[KEY_EDITED] = false
        savedState[KEY_COLOR] = CategoryRules.suggestedColor(usedColors)
        savedState[KEY_OPEN] = true
    }

    fun setName(name: String) {
        if (!isOpen || name == this.name) return
        savedState[KEY_NAME] = name
        savedState[KEY_EDITED] = true
    }

    fun setColor(color: Int) {
        if (isOpen) savedState[KEY_COLOR] = color
    }

    /** The name is refused: show why even when the field was not edited. */
    fun markEdited() {
        savedState[KEY_EDITED] = true
    }

    fun close() {
        savedState[KEY_OPEN] = false
    }

    private companion object {
        const val KEY_OPEN = "newCategoryOpen"
        const val KEY_NAME = "newCategoryName"
        const val KEY_COLOR = "newCategoryColor"
        const val KEY_EDITED = "newCategoryEdited"
    }
}
