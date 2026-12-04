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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseUsage
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The category list, below a "Favourites" section when at least one exercise is starred (EXR-03). */
@Composable
internal fun CategoryList(
    state: ExercisePickerUiState,
    onCategoryClick: (Long) -> Unit,
    rowActions: PickerRowActions,
) {
    if (state.categories.isEmpty() && state.favourites.isEmpty()) {
        EmptyMessage(stringResource(R.string.picker_no_categories))
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        if (state.favourites.isNotEmpty()) {
            item(key = "favourites") { SectionHeader(stringResource(R.string.picker_favourites)) }
            items(state.favourites, key = { "favourite-${it.id}" }) { exercise ->
                ExerciseRow(exercise, state.showUsage, rowActions)
            }
        }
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
internal fun ExerciseList(
    header: String,
    emptyText: String,
    exercises: List<PickerExerciseUi>,
    showUsage: Boolean,
    rowActions: PickerRowActions,
) {
    if (exercises.isEmpty()) {
        EmptyMessage(emptyText)
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item(key = "header") { SectionHeader(header) }
        items(exercises, key = { it.id }) { exercise -> ExerciseRow(exercise, showUsage, rowActions) }
    }
}

/**
 * One exercise: its name, its category where categories mix, its usage line when switched on, its star and its menu.
 * Tapping the row chooses the exercise; the star toggles without leaving the list.
 */
@Composable
private fun ExerciseRow(
    exercise: PickerExerciseUi,
    showUsage: Boolean,
    actions: PickerRowActions,
) {
    PickerRow(onClick = { actions.onExerciseClick(exercise.id) }) {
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
            if (showUsage) UsageLine(exercise.usage)
        }
        FavouriteStar(exercise, actions.onFavouriteChange)
        ExerciseMenu(
            exercise.name,
            onViewHistory = { actions.onViewHistoryClick(exercise.id) },
            onEdit = { actions.onEditExerciseClick(exercise.id) },
        )
    }
}

/** "3 workouts, last 2 Mar 2026", or "Never logged"; the date in the device's medium date format. */
@Composable
private fun UsageLine(usage: ExerciseUsage?) {
    val locale = LocalConfiguration.current.locales[0]
    Text(
        text =
            if (usage == null) {
                stringResource(R.string.picker_usage_never)
            } else {
                pluralStringResource(
                    R.plurals.picker_usage,
                    usage.workoutCount,
                    usage.workoutCount,
                    usage.lastDate.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)),
                )
            },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The star of a row, a toggle announced as "Add ... to favourites" or "Remove ... from favourites". */
@Composable
private fun FavouriteStar(
    exercise: PickerExerciseUi,
    onFavouriteChange: (Long, Boolean) -> Unit,
) {
    IconButton(onClick = { onFavouriteChange(exercise.id, !exercise.isFavourite) }) {
        if (exercise.isFavourite) {
            Icon(
                SetsmithIcons.Star,
                contentDescription = stringResource(R.string.picker_favourite_remove, exercise.name),
                tint = MaterialTheme.colorScheme.primary,
            )
        } else {
            Icon(
                SetsmithIcons.StarOutline,
                contentDescription = stringResource(R.string.picker_favourite_add, exercise.name),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The menu of one exercise row: "View history" and "Edit exercise". The row's own tap chooses the exercise. */
@Composable
private fun ExerciseMenu(
    name: String,
    onViewHistory: () -> Unit,
    onEdit: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(SetsmithIcons.MoreVert, contentDescription = stringResource(R.string.picker_exercise_options, name))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.picker_view_history)) },
                onClick = {
                    expanded = false
                    onViewHistory()
                },
            )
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
