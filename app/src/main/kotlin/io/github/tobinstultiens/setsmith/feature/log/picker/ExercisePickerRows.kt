package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseUsage
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Test tags of an exercise's row (the whole 48 dp row, star included) and of its tap area (without the star). */
internal fun exerciseRowTag(exerciseId: Long) = "picker-exercise-row-$exerciseId"

internal fun exerciseTapAreaTag(exerciseId: Long) = "picker-exercise-tap-$exerciseId"

/**
 * One exercise: its name on one line (an ellipsis when too long), under it its category where categories mix and
 * its usage line when switched on, and the star as a separate 48 dp target at the end. Tapping the name area
 * chooses the exercise; pressing and holding it opens the menu with "View history" and "Edit exercise", which
 * TalkBack gets as custom actions on the same area. The star toggles without leaving the list.
 */
@Composable
internal fun ExerciseRow(
    exercise: PickerExerciseUi,
    showUsage: Boolean,
    actions: PickerRowActions,
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val viewHistory = { actions.onViewHistoryClick(exercise.id) }
    val edit = { actions.onEditExerciseClick(exercise.id) }
    val viewHistoryLabel = stringResource(R.string.picker_view_history)
    val editLabel = stringResource(R.string.picker_edit_exercise)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().testTag(exerciseRowTag(exercise.id)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .testTag(exerciseTapAreaTag(exercise.id))
                            .combinedClickable(
                                role = Role.Button,
                                onClick = { actions.onExerciseClick(exercise.id) },
                                onLongClick = { menuOpen = true },
                                onLongClickLabel = stringResource(R.string.picker_row_actions),
                            ).semantics(mergeDescendants = true) {
                                customActions =
                                    listOf(
                                        CustomAccessibilityAction(viewHistoryLabel) {
                                            viewHistory()
                                            true
                                        },
                                        CustomAccessibilityAction(editLabel) {
                                            edit()
                                            true
                                        },
                                    )
                            }.heightIn(min = Spacing.MinTouchTarget)
                            .padding(start = Spacing.Lg, top = Spacing.Xs, bottom = Spacing.Xs),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    SecondLine(exercise, showUsage)
                }
                ExerciseMenu(menuOpen, { menuOpen = false }, viewHistory, edit)
            }
            FavouriteStar(exercise, actions.onFavouriteChange)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** The category (where categories mix) and the usage (when switched on) on one line, so a row has two lines at most. */
@Composable
private fun SecondLine(
    exercise: PickerExerciseUi,
    showUsage: Boolean,
) {
    if (exercise.categoryName == null && !showUsage) return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        if (exercise.categoryName != null) {
            if (exercise.categoryColor != null) CategoryMarker(color = Color(exercise.categoryColor))
            Text(
                text = exercise.categoryName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        if (showUsage) UsageLine(exercise.usage, Modifier.weight(1f, fill = false))
    }
}

/** "3 workouts, last 2 Mar 2026", or "Never logged"; the date in the device's medium date format. */
@Composable
private fun UsageLine(
    usage: ExerciseUsage?,
    modifier: Modifier,
) {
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
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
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

/** The menu of one exercise row, opened by pressing and holding it: "View history" and "Edit exercise". */
@Composable
private fun ExerciseMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onViewHistory: () -> Unit,
    onEdit: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.picker_view_history)) },
            onClick = {
                onDismiss()
                onViewHistory()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.picker_edit_exercise)) },
            onClick = {
                onDismiss()
                onEdit()
            },
        )
    }
}

/** A flat, divided row of 48 dp that is one tap target (a category). */
@Composable
internal fun PickerRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier =
                modifier
                    .fillMaxWidth()
                    .combinedClickable(role = Role.Button, onClick = onClick)
                    .heightIn(min = Spacing.MinTouchTarget)
                    .padding(horizontal = Spacing.Lg, vertical = Spacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
            content = content,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
