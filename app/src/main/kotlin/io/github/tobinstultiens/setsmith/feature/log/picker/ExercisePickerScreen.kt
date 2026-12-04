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
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseUsage
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDate

/**
 * The exercise picker: the category list with a search field, the exercises of one category, or the search
 * results across all categories. The category list offers "Edit categories", which opens category management.
 * Every list offers a new exercise (in the open category, if one is open), and every exercise row has a menu with
 * "Edit exercise" and "View history" (the exercise's overview, which does not choose it); tapping the row itself still chooses the exercise.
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
    onFavouriteChange: (exerciseId: Long, isFavourite: Boolean) -> Unit = { _, _ -> },
    onShowUsageChange: (Boolean) -> Unit = {},
    onViewHistoryClick: (exerciseId: Long) -> Unit = {},
) {
    val rowActions = PickerRowActions(onExerciseClick, onEditExerciseClick, onFavouriteChange, onViewHistoryClick)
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
                    PickerMenu(state.showUsage, onShowUsageChange)
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (state.showsSearchField) SearchField(state.query, onQueryChange)
            if (state.isLimitedToType) SameTypeOnlyNote()
            if (!state.isLoading) {
                when (state.mode) {
                    PickerMode.CATEGORIES -> {
                        CategoryList(state, onCategoryClick, rowActions)
                    }

                    PickerMode.CATEGORY_EXERCISES -> {
                        ExerciseList(
                            header = stringResource(R.string.picker_exercises),
                            emptyText = stringResource(R.string.picker_no_exercises),
                            exercises = state.exercises,
                            showUsage = state.showUsage,
                            rowActions = rowActions,
                        )
                    }

                    PickerMode.SEARCH_RESULTS -> {
                        ExerciseList(
                            header = stringResource(R.string.picker_results),
                            emptyText = stringResource(R.string.picker_no_results),
                            exercises = state.exercises,
                            showUsage = state.showUsage,
                            rowActions = rowActions,
                        )
                    }
                }
            }
        }
    }
}

/** The picker's menu: "Show workout count and last use", a check item stored as a setting (EXR-03). */
@Composable
private fun PickerMenu(
    showUsage: Boolean,
    onShowUsageChange: (Boolean) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(SetsmithIcons.MoreVert, contentDescription = stringResource(R.string.picker_menu))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.picker_show_usage)) },
                trailingIcon = { Checkbox(checked = showUsage, onCheckedChange = null) },
                onClick = {
                    expanded = false
                    onShowUsageChange(!showUsage)
                },
                modifier =
                    Modifier.semantics {
                        toggleableState = ToggleableState(showUsage)
                        role = Role.Checkbox
                    },
            )
        }
    }
}

/** Says that only exercises of the replaced exercise's type are listed (Replace on the home screen, LOG-07). */
@Composable
private fun SameTypeOnlyNote() {
    Text(
        text = stringResource(R.string.picker_same_type_only),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Xs),
    )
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
                    favourites =
                        listOf(PickerExerciseUi(1, "Barbell Squat", "Legs", 0xFF1976D2.toInt(), isFavourite = true)),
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
                    showUsage = true,
                    exercises =
                        listOf(
                            PickerExerciseUi(
                                1,
                                "Barbell Bench Press",
                                "Chest",
                                0xFFD32F2F.toInt(),
                                isFavourite = true,
                                usage = ExerciseUsage(12, LocalDate.of(2026, 3, 2)),
                            ),
                            PickerExerciseUi(2, "Barbell Row", "Back", 0xFF1976D2.toInt()),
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
