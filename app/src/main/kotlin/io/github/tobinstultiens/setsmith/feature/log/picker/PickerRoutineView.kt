package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.RoutineDayBlockView
import io.github.tobinstultiens.setsmith.shared.RoutineLogWarningDialog

/** The test tag of the picker's list of routine days. */
internal const val PICKER_ROUTINE_LIST_TAG = "picker-routine-list"

/** The test tag of the title menu's "All exercises" item. */
internal const val PICKER_ALL_EXERCISES_TAG = "picker-all-exercises"

/** What the picker's routine view can ask for: choosing what to list ([onChoose], null for all) and "Log all". */
data class PickerRoutineActions(
    val onChoose: (routineId: Long?) -> Unit = {},
    val onLogAll: (dayId: Long) -> Unit = {},
    val onConfirmLog: () -> Unit = {},
    val onDismissLogWarning: () -> Unit = {},
)

/** The picker's routine view: what it lists ([state]) and what it can ask for ([actions]). */
data class PickerRoutine(
    val state: PickerRoutineUiState,
    val actions: PickerRoutineActions = PickerRoutineActions(),
)

/**
 * The menu of the picker's title: "All exercises", then every routine in the routines' own order, the one listed
 * marked by a check (which TalkBack reads as selected).
 */
@Composable
internal fun PickerRoutineMenu(
    routine: PickerRoutine,
    expanded: Boolean,
    onDismiss: () -> Unit,
) {
    val state = routine.state
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = DpOffset(Spacing.Xl * 2, 0.dp),
    ) {
        PickerRoutineMenuItem(
            label = stringResource(R.string.picker_title_all),
            isCurrent = state.routineId == null,
            modifier = Modifier.testTag(PICKER_ALL_EXERCISES_TAG),
        ) {
            onDismiss()
            routine.actions.onChoose(null)
        }
        for (choice in state.routines) {
            PickerRoutineMenuItem(choice.name, isCurrent = choice.id == state.routineId) {
                onDismiss()
                routine.actions.onChoose(choice.id)
            }
        }
    }
}

@Composable
private fun PickerRoutineMenuItem(
    label: String,
    isCurrent: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { if (isCurrent) Icon(SetsmithIcons.Check, contentDescription = null) },
        onClick = onClick,
        modifier = modifier.semantics { selected = isCurrent },
    )
}

/**
 * The days of the chosen routine as the routine screen shows them, on the same tinted page: a block per day with its
 * exercises and set counts and "Log all". A tap on an exercise calls [onExerciseClick]. A routine without days, or a
 * search without a match, says so.
 */
@Composable
internal fun PickerRoutineList(
    routine: PickerRoutine,
    onExerciseClick: (exerciseId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = routine.state
    LazyColumn(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .testTag(PICKER_ROUTINE_LIST_TAG),
    ) {
        item(key = "top-gap") { Box(Modifier.padding(top = Spacing.Md)) }
        if (state.days.isEmpty() && !state.isLoading) {
            item(key = "empty") {
                Text(
                    stringResource(
                        if (state.isSearching) R.string.picker_no_results else R.string.picker_routine_no_days,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(Spacing.Lg).padding(top = Spacing.Xl),
                )
            }
        }
        items(state.days, key = { it.id }) { day ->
            RoutineDayBlockView(
                day = day,
                onExerciseClick = onExerciseClick,
                onLogAll = routine.actions.onLogAll,
                modifier = Modifier.padding(bottom = Spacing.Md),
            )
        }
    }
    val warning = state.logWarning
    val date = state.date
    if (warning != null && date != null) {
        RoutineLogWarningDialog(
            logged = warning.logged,
            date = date,
            onConfirm = routine.actions.onConfirmLog,
            onDismiss = routine.actions.onDismissLogWarning,
        )
    }
}
