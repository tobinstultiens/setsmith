package io.github.tobinstultiens.setsmith.feature.exercises

/** The callbacks of the category editor, grouped so the screen's signature stays readable. */
data class CategoryEditorActions(
    val onBack: () -> Unit,
    val onNameChange: (String) -> Unit,
    val onColorChange: (Int) -> Unit,
    val onSave: () -> Unit,
    val onDelete: () -> Unit,
    val onConfirmDelete: () -> Unit,
    val onDismissDelete: () -> Unit,
)
