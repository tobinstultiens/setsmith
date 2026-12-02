package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * The exercise picker: the category list with a search field, the exercises of one category, or the search
 * results across all categories. The category list offers "Edit categories", which opens category management.
 * Every list offers a new exercise (in the open category, if one is open), and every exercise row has a menu with
 * "Edit exercise"; tapping the row itself still chooses the exercise.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePickerScreen(
    state: ExercisePickerUiState,
    onBackClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCategoryClick: (categoryId: Long) -> Unit,
    onExerciseClick: (exerciseId: Long) -> Unit,
    onEditCategoriesClick: () -> Unit,
    onNewExerciseClick: () -> Unit,
    onEditExerciseClick: (exerciseId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { PickerTitle(state.category) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(onClick = onNewExerciseClick) {
                        Icon(SetsmithIcons.Add, contentDescription = stringResource(R.string.picker_new_exercise))
                    }
                    if (state.mode == PickerMode.CATEGORIES) {
                        TextButton(onClick = onEditCategoriesClick) {
                            Text(stringResource(R.string.picker_edit_categories))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (state.showsSearchField) SearchField(state.query, onQueryChange)
            if (!state.isLoading) {
                when (state.mode) {
                    PickerMode.CATEGORIES -> {
                        CategoryList(state, onCategoryClick)
                    }

                    PickerMode.CATEGORY_EXERCISES -> {
                        ExerciseList(
                            header = stringResource(R.string.picker_exercises),
                            emptyText = stringResource(R.string.picker_no_exercises),
                            exercises = state.exercises,
                            onExerciseClick = onExerciseClick,
                            onEditExerciseClick = onEditExerciseClick,
                        )
                    }

                    PickerMode.SEARCH_RESULTS -> {
                        ExerciseList(
                            header = stringResource(R.string.picker_results),
                            emptyText = stringResource(R.string.picker_no_results),
                            exercises = state.exercises,
                            onExerciseClick = onExerciseClick,
                            onEditExerciseClick = onEditExerciseClick,
                        )
                    }
                }
            }
        }
    }
}

/** Test tag of the colour marker next to the open category's name in the top bar. */
internal const val PICKER_TITLE_MARKER_TAG = "picker-title-category-marker"

/** "Choose exercise", or the open category's name next to its colour. */
@Composable
private fun PickerTitle(category: PickerCategoryUi?) {
    if (category == null) {
        Text(stringResource(R.string.picker_title))
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        CategoryMarker(color = Color(category.color), modifier = Modifier.testTag(PICKER_TITLE_MARKER_TAG))
        Text(category.name)
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    // The field keeps its own text so typing never waits for the state to come back from the ViewModel;
    // it follows the state only when the picker clears the query (back).
    var text by rememberSaveable { mutableStateOf(query) }
    LaunchedEffect(query) { if (query.isEmpty()) text = "" }
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            onQueryChange(it)
        },
        label = { Text(stringResource(R.string.picker_search_label)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
    )
}

@Composable
private fun CategoryList(
    state: ExercisePickerUiState,
    onCategoryClick: (Long) -> Unit,
) {
    if (state.categories.isEmpty()) {
        EmptyMessage(stringResource(R.string.picker_no_categories))
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item(key = "header") { SectionHeader(stringResource(R.string.picker_categories)) }
        items(state.categories, key = { it.id }) { category ->
            PickerRow(onClick = { onCategoryClick(category.id) }) {
                CategoryMarker(color = Color(category.color))
                Text(category.name, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun ExerciseList(
    header: String,
    emptyText: String,
    exercises: List<PickerExerciseUi>,
    onExerciseClick: (Long) -> Unit,
    onEditExerciseClick: (Long) -> Unit,
) {
    if (exercises.isEmpty()) {
        EmptyMessage(emptyText)
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item(key = "header") { SectionHeader(header) }
        items(exercises, key = { it.id }) { exercise ->
            PickerRow(onClick = { onExerciseClick(exercise.id) }) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(exercise.name, style = MaterialTheme.typography.bodyLarge)
                    if (exercise.categoryName != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                        ) {
                            if (exercise.categoryColor != null) CategoryMarker(color = Color(exercise.categoryColor))
                            Text(
                                text = exercise.categoryName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                ExerciseMenu(exercise.name, onEdit = { onEditExerciseClick(exercise.id) })
            }
        }
    }
}

/** The menu of one exercise row: "Edit exercise". The row's own tap chooses the exercise. */
@Composable
private fun ExerciseMenu(
    name: String,
    onEdit: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(SetsmithIcons.MoreVert, contentDescription = stringResource(R.string.picker_exercise_options, name))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.picker_edit_exercise)) },
                onClick = {
                    expanded = false
                    onEdit()
                },
            )
        }
    }
}

/** A flat, divided row of at least 48 dp that is one tap target. */
@Composable
private fun PickerRow(
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onClick)
                    .heightIn(min = Spacing.MinTouchTarget)
                    .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
            content = content,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun EmptyMessage(text: String) {
    Box(modifier = Modifier.fillMaxSize().padding(Spacing.Lg), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@PreviewLightDark
@Composable
private fun ExercisePickerCategoriesPreview() {
    SetsmithTheme {
        ExercisePickerScreen(
            state =
                ExercisePickerUiState(
                    isLoading = false,
                    categories =
                        listOf(
                            PickerCategoryUi(1, "Chest", 0xFFD32F2F.toInt()),
                            PickerCategoryUi(2, "Legs", 0xFF1976D2.toInt()),
                        ),
                ),
            onBackClick = {},
            onQueryChange = {},
            onCategoryClick = {},
            onExerciseClick = {},
            onEditCategoriesClick = {},
            onNewExerciseClick = {},
            onEditExerciseClick = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun ExercisePickerResultsPreview() {
    SetsmithTheme {
        ExercisePickerScreen(
            state =
                ExercisePickerUiState(
                    mode = PickerMode.SEARCH_RESULTS,
                    query = "pre bar",
                    isLoading = false,
                    exercises = listOf(PickerExerciseUi(1, "Barbell Bench Press", "Chest", 0xFFD32F2F.toInt())),
                ),
            onBackClick = {},
            onQueryChange = {},
            onCategoryClick = {},
            onExerciseClick = {},
            onEditCategoriesClick = {},
            onNewExerciseClick = {},
            onEditExerciseClick = {},
        )
    }
}
