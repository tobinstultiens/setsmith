package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarView
import io.github.tobinstultiens.setsmith.core.ui.component.OneLineTopBar
import io.github.tobinstultiens.setsmith.core.ui.component.TopBarAction
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons

/**
 * The calendar's top bar: back, the title and the icons for today, the other view (the icon shows the view it
 * switches to) and the filter, which is marked on its icon (a filled funnel in the accent colour, and "on" in its
 * name) while a filter is active. The overflow menu holds the display options. The date picker has only back, the
 * title and today.
 */
@Composable
internal fun CalendarTopBar(
    state: CalendarUiState,
    actions: CalendarActions,
) {
    val today =
        TopBarAction(
            SetsmithIcons.Today,
            stringResource(R.string.calendar_action_today),
            onClick = actions.onTodayClick,
        )
    OneLineTopBar(
        title = stringResource(if (state.isPicker) R.string.calendar_title_pick else R.string.calendar_title),
        navigationIcon = {
            IconButton(onClick = actions.onBack) {
                Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        },
        actions =
            if (state.isPicker) {
                listOf(
                    today,
                )
            } else {
                listOf(today, viewAction(state, actions), filterAction(state, actions))
            },
        overflow = if (state.isPicker) null else ({ OptionsMenu(state, actions) }),
    )
}

@Composable
private fun viewAction(
    state: CalendarUiState,
    actions: CalendarActions,
): TopBarAction {
    val showList = state.view == CalendarView.MONTH
    return TopBarAction(
        icon = if (showList) SetsmithIcons.List else SetsmithIcons.GridView,
        description = stringResource(if (showList) R.string.calendar_show_list else R.string.calendar_show_month),
        onClick = { actions.onViewChange(if (showList) CalendarView.LIST else CalendarView.MONTH) },
    )
}

@Composable
private fun filterAction(
    state: CalendarUiState,
    actions: CalendarActions,
): TopBarAction {
    val isActive = state.filter.isActive
    return TopBarAction(
        icon = if (isActive) SetsmithIcons.FilterOn else SetsmithIcons.Filter,
        description = stringResource(if (isActive) R.string.calendar_filter_on else R.string.calendar_filter),
        tint = if (isActive) MaterialTheme.colorScheme.primary else Color.Unspecified,
        onClick = actions.onFilterClick,
    )
}

/** The overflow menu with the display options, shown as checkable entries; they exist nowhere else. */
@Composable
private fun OptionsMenu(
    state: CalendarUiState,
    actions: CalendarActions,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(SetsmithIcons.MoreVert, contentDescription = stringResource(R.string.calendar_options))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            val options = state.options
            if (state.view == CalendarView.MONTH) {
                OptionItem(R.string.calendar_option_one_dot, options.oneDot, actions.onOneDotChange)
            } else {
                OptionItem(R.string.calendar_option_list_dots, options.listShowDots, actions.onListShowDotsChange)
                OptionItem(
                    R.string.calendar_option_list_category_names,
                    options.listShowCategoryNames,
                    actions.onListShowCategoryNamesChange,
                )
                OptionItem(R.string.calendar_option_list_sets, options.listShowSets, actions.onListShowSetsChange)
            }
        }
    }
}

@Composable
private fun OptionItem(
    label: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { Checkbox(checked = checked, onCheckedChange = null) },
        onClick = { onChange(!checked) },
        modifier =
            Modifier.semantics {
                role = Role.Checkbox
                toggleableState = ToggleableState(checked)
            },
    )
}
