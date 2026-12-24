package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice
import io.github.tobinstultiens.setsmith.core.ui.component.OneLineTopBar
import io.github.tobinstultiens.setsmith.core.ui.component.TopBarAction
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * The exercise picker (UI-08): a one-line top bar (back, the title, the add action for a new exercise in the open
 * category, if one is open, and an overflow menu with "Edit categories" and "Show usage"), the search field directly
 * under it, and the category list, the exercises of one category or the search results across all categories as
 * 48 dp rows. Tapping an exercise chooses it; pressing and holding it opens a menu with "Edit exercise" and "View
 * history" (the exercise's overview, which does not choose it), also offered to TalkBack as custom actions; the
 * star is a target of its own. With [isManaging] (the drawer's "Exercises") the title is "Exercises" and a tap
 * opens the editor; the route decides what the tap does, the rows are the same.
 *
 * Under the search field (inside a category, where there is none, under the bar) a row of equipment chips (EQP-03)
 * limits every list to the chosen equipment, with [onEquipmentClick] for a tap (null is "All"); it is not shown while
 * a routine is listed.
 *
 * While [routine] is still loading it is not known whether all exercises or a routine will be listed (LOG-12): there
 * is no title, no chip row and no list until then.
 */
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
    isManaging: Boolean = false,
    onFavouriteChange: (exerciseId: Long, isFavourite: Boolean) -> Unit = { _, _ -> },
    onShowUsageChange: (Boolean) -> Unit = {},
    onViewHistoryClick: (exerciseId: Long) -> Unit = {},
    routine: PickerRoutine? = null,
    onEquipmentClick: (EquipmentChoice?) -> Unit = {},
) {
    val rowActions = PickerRowActions(onExerciseClick, onEditExerciseClick, onFavouriteChange, onViewHistoryClick)
    var titleMenuOpen by rememberSaveable { mutableStateOf(false) }
    val routineChosen = routine?.state?.routineId != null
    val listed = listedState(state, routine)
    val title = pickerTitle(state, routine, isManaging)
    // The title is a menu while the picker lists all categories or the routine; inside a category it names it.
    val hasTitleAction = routine != null && !listed.isLoading && (routineChosen || state.category == null)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            Box {
                PickerTopBar(
                    title = title,
                    state = state,
                    titleAction = { titleMenuOpen = true }.takeIf { hasTitleAction },
                    onBackClick = onBackClick,
                    onNewExerciseClick = onNewExerciseClick,
                    onShowUsageChange = onShowUsageChange,
                    onEditCategoriesClick = onEditCategoriesClick,
                )
                if (routine != null) PickerRoutineMenu(routine, titleMenuOpen) { titleMenuOpen = false }
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (state.showsSearchField || routineChosen) SearchField(state.query, onQueryChange)
            // The equipment chips work on the library, not on a routine's days (EQP-03).
            if (!routineChosen && listed.equipmentChips.isNotEmpty()) {
                EquipmentChipRow(listed.equipmentChips, onEquipmentClick)
            }
            if (state.isLimitedToType) SameTypeOnlyNote()
            when {
                routineChosen && routine != null -> {
                    PickerRoutineList(routine, onExerciseClick)
                }

                !listed.isLoading -> {
                    PickerContent(state, onCategoryClick, rowActions, onShowAllEquipment = { onEquipmentClick(null) })
                }
            }
        }
    }
}

/** [state] as it is to be listed: still loading, and without chips, while it is unknown whether a routine is listed. */
private fun listedState(
    state: ExercisePickerUiState,
    routine: PickerRoutine?,
): ExercisePickerUiState =
    if (routine?.state?.isLoading == true) state.copy(isLoading = true, equipmentChips = emptyList()) else state

/** The title: the routine listed, else the open category, else what the picker is for; none while that is unknown. */
@Composable
private fun pickerTitle(
    state: ExercisePickerUiState,
    routine: PickerRoutine?,
    isManaging: Boolean,
): String {
    if (routine?.state?.isLoading == true) return ""
    return routine?.state?.routine?.name
        ?: state.category?.name
        ?: stringResource(
            when {
                routine != null -> R.string.picker_title_all
                isManaging -> R.string.picker_title_manage
                else -> R.string.picker_title
            },
        )
}

@Composable
private fun PickerTopBar(
    title: String,
    state: ExercisePickerUiState,
    titleAction: (() -> Unit)?,
    onBackClick: () -> Unit,
    onNewExerciseClick: () -> Unit,
    onShowUsageChange: (Boolean) -> Unit,
    onEditCategoriesClick: () -> Unit,
) {
    OneLineTopBar(
        title = title,
        onTitleClick = titleAction,
        titleClickLabel = stringResource(R.string.picker_switch_label, title),
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        },
        actions =
            listOf(
                TopBarAction(
                    SetsmithIcons.Add,
                    stringResource(R.string.picker_new_exercise),
                    onClick = onNewExerciseClick,
                ),
            ),
        overflow = {
            PickerMenu(
                showUsage = state.showUsage,
                canEditCategories = state.mode == PickerMode.CATEGORIES,
                onShowUsageChange = onShowUsageChange,
                onEditCategoriesClick = onEditCategoriesClick,
            )
        },
    )
}

/** The list below the search field: the categories, the exercises of the open category or the search results. */
@Composable
private fun PickerContent(
    state: ExercisePickerUiState,
    onCategoryClick: (Long) -> Unit,
    rowActions: PickerRowActions,
    onShowAllEquipment: () -> Unit,
) {
    if (state.isEmptyForEquipment) {
        EquipmentEmptyMessage(onShowAllEquipment)
        return
    }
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

/**
 * The picker's overflow menu: "Edit categories" (in the category list) and "Show workout count and last use"
 * (called "Show usage" in the issue), a check item stored as a setting (EXR-03).
 */
@Composable
private fun PickerMenu(
    showUsage: Boolean,
    canEditCategories: Boolean,
    onShowUsageChange: (Boolean) -> Unit,
    onEditCategoriesClick: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(SetsmithIcons.MoreVert, contentDescription = stringResource(R.string.picker_menu))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (canEditCategories) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.picker_edit_categories)) },
                    onClick = {
                        expanded = false
                        onEditCategoriesClick()
                    },
                )
            }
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg, vertical = Spacing.Xs),
    )
}
