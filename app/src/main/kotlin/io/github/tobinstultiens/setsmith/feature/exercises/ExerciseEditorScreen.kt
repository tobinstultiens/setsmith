package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.core.os.ConfigurationCompat
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.SetField
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeImpact
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitChangeMode
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseContents
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.component.FormMenuItem
import io.github.tobinstultiens.setsmith.core.ui.component.FormTopBar
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.text.NumberFormat
import java.util.Locale

/**
 * Creates an exercise or changes one: its name (the error inline under the field), notes, link, category, type and,
 * for types that record weight, the unit its weights are shown in and its own weight increment; a default rest time,
 * a default graph and the favourite star (EXR-03). Changes that rewrite the logged sets ask first;
 * an existing exercise can be deleted after a confirmation that states how many logged sets go with it.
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

@Composable
private fun ExerciseForm(
    state: ExerciseEditorUiState,
    actions: ExerciseEditorActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.Lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        // "Save and new" empties the form: the text fields start over with the next generation.
        key(state.formGeneration) {
            NameField(state.name, state.nameError, actions.onNameChange)
            NotesField(state.notes, actions.onNotesChange)
            LinkField(state.link, state.linkError, actions.extras.onLinkChange)
        }
        CategoryChoice(state, actions.onCategoryChange, actions.newCategory.onOpen)
        Choice(
            label = stringResource(R.string.exercise_type),
            selected = stringResource(state.type.label()),
            options = ExerciseType.entries.map { it to stringResource(it.label()) },
            onSelect = actions.onTypeChange,
        )
        if (state.showsWeightUnit) WeightUnitChoice(state, actions.onWeightUnitChange)
        // The increment follows the form's unit: it starts over when the unit it is shown in changes.
        key(state.formGeneration, state.incrementUnit) {
            if (state.showsWeightUnit) IncrementField(state, actions.extras.onIncrementChange)
            RestField(state.restSeconds, state.restError, actions.extras.onRestChange)
        }
        DefaultGraphChoice(state, actions.extras.onDefaultGraphChange)
        FavouriteSwitch(state.isFavourite, actions.extras.onFavouriteChange)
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

@Composable
private fun NotesField(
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

@Composable
private fun CategoryChoice(
    state: ExerciseEditorUiState,
    onSelect: (Long) -> Unit,
    onNew: () -> Unit,
) {
    if (state.categories.isEmpty()) {
        Text(
            text = stringResource(R.string.exercise_no_categories),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        TextButton(onClick = onNew, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
            Icon(SetsmithIcons.Add, contentDescription = null)
            Text(stringResource(R.string.exercise_new_category), modifier = Modifier.padding(start = Spacing.Xs))
        }
        return
    }
    val selected = state.categories.firstOrNull { it.id == state.categoryId }
    Choice(
        label = stringResource(R.string.exercise_category),
        selected = selected?.name.orEmpty(),
        marker = selected?.color,
        options = state.categories.map { it.id to it.name },
        markers = state.categories.associate { it.id to it.color },
        onSelect = onSelect,
        newEntry = NewEntry(stringResource(R.string.exercise_new_category), onNew),
    )
}

/** A last entry of a [Choice] that does not choose a value but starts something (a plus icon, then [label]). */
internal class NewEntry(
    val label: String,
    val onClick: () -> Unit,
)

/**
 * A labelled value that opens a menu of [options] when tapped: a flat row of at least 48 dp, divided like a list
 * row. [markers] puts a category colour next to an option.
 */
@Composable
internal fun <T> Choice(
    label: String,
    selected: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
    marker: Int? = null,
    markers: Map<T, Int> = emptyMap(),
    newEntry: NewEntry? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Box {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.DropdownList, onClickLabel = label) { expanded = true }
                        .heightIn(min = Spacing.MinTouchTarget),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                if (marker != null) CategoryMarker(color = Color(marker))
                Text(selected, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Icon(SetsmithIcons.ChevronRight, contentDescription = null)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                for ((value, text) in options) {
                    DropdownMenuItem(
                        text = { Text(text) },
                        leadingIcon = markers[value]?.let { color -> { CategoryMarker(color = Color(color)) } },
                        onClick = {
                            expanded = false
                            onSelect(value)
                        },
                    )
                }
                if (newEntry != null) {
                    DropdownMenuItem(
                        text = { Text(newEntry.label) },
                        leadingIcon = { Icon(SetsmithIcons.Add, contentDescription = null) },
                        onClick = {
                            expanded = false
                            newEntry.onClick()
                        },
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun WeightUnitChoice(
    state: ExerciseEditorUiState,
    onSelect: (ExerciseWeightUnit) -> Unit,
) {
    Text(
        stringResource(R.string.exercise_weight_unit),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
    Row(modifier = Modifier.fillMaxWidth().selectableGroup()) {
        for (unit in ExerciseWeightUnit.entries) {
            val text =
                when (unit) {
                    ExerciseWeightUnit.APP_DEFAULT -> {
                        stringResource(
                            R.string.exercise_unit_app_default,
                            stringResource(state.appUnitSystem.weightLabel()),
                        )
                    }

                    ExerciseWeightUnit.KILOGRAMS -> {
                        stringResource(R.string.unit_kilograms)
                    }

                    ExerciseWeightUnit.POUNDS -> {
                        stringResource(R.string.unit_pounds)
                    }
                }
            Row(
                modifier =
                    Modifier
                        .heightIn(min = Spacing.MinTouchTarget)
                        .selectable(selected = unit == state.weightUnit, role = Role.RadioButton) { onSelect(unit) }
                        .padding(end = Spacing.Md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = unit == state.weightUnit, onClick = null)
                Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = Spacing.Xs))
            }
        }
    }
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
    )

@PreviewLightDark
@Composable
private fun ExerciseEditorScreenPreview() {
    SetsmithTheme { ExerciseEditorScreen(state = previewState, actions = previewActions) }
}
