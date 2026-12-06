package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseNameError
import io.github.tobinstultiens.setsmith.core.ui.component.FormMenuItem
import io.github.tobinstultiens.setsmith.core.ui.component.FormTopBar
import io.github.tobinstultiens.setsmith.core.ui.component.TopBarAction
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * Creates an exercise or changes one (UI-14). Both modes start with the same top half: the name (the error inline
 * under the field), the category as chips and "What you log". A new exercise then has a closed "More options" (notes,
 * link, weight unit, rest time) and nothing else: the weight step, the graph that opens first and the favourite star
 * only matter once it is trained. An existing exercise shows notes and link, a "Defaults" section, and the favourite
 * star in the top bar. Changes that rewrite the logged sets ask first; an existing exercise can be deleted after a
 * confirmation that states how many logged sets go with it.
 */
@Composable
fun ExerciseEditorScreen(
    state: ExerciseEditorUiState,
    actions: ExerciseEditorActions,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(if (state.isNew) R.string.exercise_new else R.string.exercise_edit)
    val menu =
        if (state.isNew) {
            listOf(FormMenuItem(stringResource(R.string.exercise_save_and_new), actions.onSaveAndNew, state.canSave))
        } else {
            listOf(FormMenuItem(stringResource(R.string.exercise_delete), actions.onDelete, destructive = true))
        }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            FormTopBar(
                title = title,
                onBack = actions.onBack,
                onSave = actions.onSave,
                saveEnabled = state.canSave && !state.isLoading,
                menu = if (state.isLoading) emptyList() else menu,
                extraActions =
                    if (state.isLoading || state.isNew) emptyList() else listOf(favouriteAction(state, actions)),
            )
        },
    ) { padding ->
        if (!state.isLoading) ExerciseForm(state, actions, Modifier.padding(padding))
    }
    state.typeChange?.let { TypeChangeConfirmation(it, actions) }
    state.unitChange?.let { WeightUnitQuestion(it, actions) }
    state.deletion?.let { DeleteConfirmation(state.storedName, it, actions) }
    state.newCategory?.let { NewCategoryDialog(it, actions.newCategory) }
}

/** The favourite star of an existing exercise: filled and in the accent colour when on, named with its state. */
@Composable
private fun favouriteAction(
    state: ExerciseEditorUiState,
    actions: ExerciseEditorActions,
) = TopBarAction(
    icon = if (state.isFavourite) SetsmithIcons.Star else SetsmithIcons.StarOutline,
    description = stringResource(R.string.exercise_favourite),
    tint = if (state.isFavourite) MaterialTheme.colorScheme.primary else Color.Unspecified,
    stateDescription =
        stringResource(if (state.isFavourite) R.string.exercise_favourite_on else R.string.exercise_favourite_off),
    onClick = { actions.extras.onFavouriteChange(!state.isFavourite) },
)

@Composable
private fun ExerciseForm(
    state: ExerciseEditorUiState,
    actions: ExerciseEditorActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
    ) {
        // "Save and new" empties the form: the text fields start over with the next generation.
        key(state.formGeneration) { NameField(state.name, state.nameError, actions.onNameChange) }
        CategoryChips(state, actions.onCategoryChange, actions.newCategory.onOpen)
        WhatYouLog(state, actions.onMeasureToggle)
        if (state.isNew) {
            MoreOptions(state, actions)
        } else {
            key(state.formGeneration) {
                NotesField(state.notes, actions.onNotesChange)
                LinkField(state.link, state.linkError, actions.extras.onLinkChange)
            }
            DefaultsSection(state, actions)
        }
        state.lastSaved?.let {
            Text(
                text = stringResource(R.string.exercise_saved, it),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The name keeps its own text state, so typing is never slowed by a round trip through the ViewModel. */
@Composable
private fun NameField(
    initial: String,
    error: ExerciseNameError?,
    onNameChange: (String) -> Unit,
) {
    val text = rememberTextFieldState(initial)
    val currentOnChange by rememberUpdatedState(onNameChange)
    LaunchedEffect(text) {
        snapshotFlow { text.text.toString() }.collect { currentOnChange(it) }
    }
    TextField(
        state = text,
        label = { Text(stringResource(R.string.exercise_name)) },
        isError = error != null,
        supportingText =
            error?.let {
                {
                    Text(
                        stringResource(
                            when (it) {
                                ExerciseNameError.EMPTY -> R.string.exercise_name_empty
                                ExerciseNameError.TAKEN -> R.string.exercise_name_taken
                            },
                        ),
                    )
                }
            },
        lineLimits = TextFieldLineLimits.SingleLine,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The notes of an exercise: on the edit page always, on the new page inside "More options". */
@Composable
internal fun NotesField(
    initial: String,
    onNotesChange: (String) -> Unit,
) {
    val text = rememberTextFieldState(initial)
    val currentOnChange by rememberUpdatedState(onNotesChange)
    LaunchedEffect(text) {
        snapshotFlow { text.text.toString() }.collect { currentOnChange(it) }
    }
    TextField(
        state = text,
        label = { Text(stringResource(R.string.exercise_notes)) },
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 6),
        modifier = Modifier.fillMaxWidth(),
    )
}

private val previewState =
    ExerciseEditorUiState(
        isLoading = false,
        isNew = false,
        storedName = "Barbell Bench Press",
        name = "Barbell Bench Press",
        notes = "Pause on the chest",
        categoryId = 1,
        categories =
            listOf(
                EditorCategoryUi(1, "Chest", 0xFFE53935.toInt()),
                EditorCategoryUi(2, "Legs", 0xFF6D4C41.toInt()),
            ),
        canSave = true,
        loggedSets = 42,
    )

@PreviewLightDark
@Composable
private fun ExerciseEditorScreenPreview() {
    SetsmithTheme { ExerciseEditorScreen(state = previewState, actions = previewActions) }
}

@PreviewLightDark
@Composable
private fun NewExerciseScreenPreview() {
    SetsmithTheme { ExerciseEditorScreen(state = previewState.copy(isNew = true), actions = previewActions) }
}
