package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryContents
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** Diameter of a colour swatch; its touch target is [Spacing.MinTouchTarget]. */
private val SwatchSize = 36.dp

/** Width of the ring around the chosen swatch. */
private val SelectedRingWidth = 3.dp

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

/**
 * Creates a category or changes one: its name, with the error inline under the field, and its colour from the
 * palette. An existing category can be deleted; the confirmation states how many exercises and logged sets go
 * with it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryEditorScreen(
    state: CategoryEditorUiState,
    actions: CategoryEditorActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (state.isNew) R.string.category_new else R.string.category_edit)) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (!state.isNew && !state.isLoading) {
                        TextButton(onClick = actions.onDelete) { Text(stringResource(R.string.category_delete)) }
                    }
                },
            )
        },
    ) { padding ->
        if (!state.isLoading) CategoryForm(state, actions, Modifier.padding(padding))
    }
    state.deletion?.let { DeleteConfirmation(state.storedName, it, actions) }
}

@Composable
private fun CategoryForm(
    state: CategoryEditorUiState,
    actions: CategoryEditorActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        NameField(state.name, state.nameError, actions.onNameChange)
        Text(stringResource(R.string.category_colour), style = MaterialTheme.typography.labelLarge)
        ColorChoices(state.colors, state.color, actions.onColorChange)
        Button(onClick = actions.onSave, enabled = state.canSave, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.category_save))
        }
    }
}

/** The name keeps its own text state, so typing is never slowed by a round trip through the ViewModel. */
@Composable
private fun NameField(
    initial: String,
    error: CategoryNameError?,
    onNameChange: (String) -> Unit,
) {
    val text = rememberTextFieldState(initial)
    val currentOnChange by rememberUpdatedState(onNameChange)
    LaunchedEffect(text) {
        snapshotFlow { text.text.toString() }.collect { currentOnChange(it) }
    }
    TextField(
        state = text,
        label = { Text(stringResource(R.string.category_name)) },
        isError = error != null,
        supportingText =
            error?.let {
                {
                    Text(
                        stringResource(
                            when (it) {
                                CategoryNameError.EMPTY -> R.string.category_name_empty
                                CategoryNameError.TAKEN -> R.string.category_name_taken
                            },
                        ),
                    )
                }
            },
        lineLimits = TextFieldLineLimits.SingleLine,
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorChoices(
    colors: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    FlowRow(modifier = Modifier.fillMaxWidth().selectableGroup()) {
        for (color in colors) {
            val isSelected = color == selected
            val name = stringResource(colorName(color))
            Box(
                modifier =
                    Modifier
                        .size(Spacing.MinTouchTarget)
                        .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(color) }
                        .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(SwatchSize)
                            .clip(CircleShape)
                            .background(Color(color))
                            .then(
                                if (isSelected) {
                                    Modifier.border(
                                        BorderStroke(SelectedRingWidth, MaterialTheme.colorScheme.onSurface),
                                        CircleShape,
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                )
            }
        }
    }
}

@Composable
private fun DeleteConfirmation(
    name: String,
    deletion: PendingDeletion,
    actions: CategoryEditorActions,
) {
    val exercises =
        pluralStringResource(
            R.plurals.category_delete_exercises,
            deletion.contents.exerciseCount,
            deletion.contents.exerciseCount,
        )
    val sets =
        pluralStringResource(R.plurals.category_delete_sets, deletion.contents.setCount, deletion.contents.setCount)
    val message = stringResource(R.string.category_delete_message, exercises, sets)
    ConfirmationDialog(
        title = stringResource(R.string.category_delete_title, name),
        message =
            if (deletion.countsChanged) {
                stringResource(R.string.category_delete_changed) + "\n\n" + message
            } else {
                message
            },
        confirmLabel = stringResource(R.string.category_delete),
        dismissLabel = stringResource(R.string.category_cancel),
        onConfirm = actions.onConfirmDelete,
        onDismiss = actions.onDismissDelete,
    )
}

@PreviewLightDark
@Composable
private fun CategoryEditorScreenPreview() {
    SetsmithTheme {
        CategoryEditorScreen(
            state =
                CategoryEditorUiState(
                    isLoading = false,
                    isNew = false,
                    storedName = "Chest",
                    name = "chest",
                    color = CategoryRules.palette[0],
                    nameError = CategoryNameError.TAKEN,
                ),
            actions = CategoryEditorActions({}, {}, {}, {}, {}, {}, {}),
        )
    }
}

@PreviewLightDark
@Composable
private fun CategoryDeleteConfirmationPreview() {
    SetsmithTheme {
        CategoryEditorScreen(
            state =
                CategoryEditorUiState(
                    isLoading = false,
                    isNew = false,
                    storedName = "Chest",
                    name = "Chest",
                    color = CategoryRules.palette[0],
                    canSave = true,
                    deletion =
                        PendingDeletion(
                            CategoryContents(exerciseCount = 5, setCount = 1),
                            countsChanged = false,
                        ),
                ),
            actions = CategoryEditorActions({}, {}, {}, {}, {}, {}, {}),
        )
    }
}
