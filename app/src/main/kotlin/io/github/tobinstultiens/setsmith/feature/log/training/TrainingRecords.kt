package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import kotlinx.coroutines.flow.filter

/**
 * Shows the "New personal record" notice as a snackbar when [show] turns true. The ViewModel is told as soon as
 * it is on screen, so the state is cleared and a rotation does not show it again. With [exerciseName] the record
 * was set on that exercise just before a superset jump (LOG-11) brought the user here, and the notice names it.
 */
@Composable
internal fun RecordNotice(
    show: Boolean,
    exerciseName: String?,
    snackbarHostState: SnackbarHostState,
    onShown: () -> Unit,
) {
    val message =
        if (exerciseName == null) {
            stringResource(R.string.training_record_notice)
        } else {
            stringResource(R.string.training_record_notice_for, exerciseName)
        }
    val currentMessage by rememberUpdatedState(message)
    val currentOnShown by rememberUpdatedState(onShown)
    val currentShow by rememberUpdatedState(show)
    LaunchedEffect(Unit) {
        snapshotFlow { currentShow }.filter { it }.collect {
            currentOnShown()
            snackbarHostState.showSnackbar(currentMessage)
        }
    }
}

/**
 * The top bar menu of an exercise: the way to its statistics (every type) and, for an exercise with weight and
 * reps (the callbacks are not null), to its records and to the calculators (TLS-02); for every exercise that records
 * weight also to the plate calculator (TLS-03).
 */
@Composable
internal fun RecordsMenu(
    onRecordsClick: (() -> Unit)?,
    onOneRepMaxClick: (() -> Unit)?,
    onSetCalculatorClick: (() -> Unit)?,
    onPlateCalculatorClick: (() -> Unit)?,
    onStatisticsClick: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(SetsmithIcons.MoreVert, contentDescription = stringResource(R.string.action_more_options))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (onRecordsClick != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.training_menu_records)) },
                    onClick = {
                        expanded = false
                        onRecordsClick()
                    },
                )
            }
            if (onOneRepMaxClick != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.tools_menu_one_rep_max)) },
                    onClick = {
                        expanded = false
                        onOneRepMaxClick()
                    },
                )
            }
            if (onSetCalculatorClick != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.tools_menu_set_calculator)) },
                    onClick = {
                        expanded = false
                        onSetCalculatorClick()
                    },
                )
            }
            if (onPlateCalculatorClick != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.tools_menu_plate_calculator)) },
                    onClick = {
                        expanded = false
                        onPlateCalculatorClick()
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.training_menu_statistics)) },
                onClick = {
                    expanded = false
                    onStatisticsClick()
                },
            )
        }
    }
}
