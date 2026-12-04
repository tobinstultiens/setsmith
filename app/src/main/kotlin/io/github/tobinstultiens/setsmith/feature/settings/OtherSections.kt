package io.github.tobinstultiens.setsmith.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader

/** The section "Rest timer" (TLS-01): the same options as the panel on the training screen. */
@Composable
internal fun RestTimerSection(
    options: RestTimerOptions,
    actions: SettingsActions,
) {
    SectionHeader(stringResource(R.string.settings_rest_header))
    SwitchRow(
        title = stringResource(R.string.settings_rest_auto_start),
        summary = stringResource(R.string.settings_rest_auto_start_summary),
        checked = options.autoStart,
        onCheckedChange = actions.onRestAutoStartChange,
    )
    SwitchRow(
        title = stringResource(R.string.settings_rest_vibrate),
        checked = options.vibrate,
        onCheckedChange = actions.onRestVibrateChange,
    )
    SwitchRow(
        title = stringResource(R.string.settings_rest_beep),
        checked = options.beep,
        onCheckedChange = actions.onRestBeepChange,
    )
    val volume = options.beepVolumePercent
    StepperRow(
        title = stringResource(R.string.settings_rest_beep_volume),
        value = stringResource(R.string.settings_rest_beep_volume_value, volume),
        stepper =
            Stepper(
                decreaseLabel = stringResource(R.string.settings_rest_beep_volume_decrease),
                increaseLabel = stringResource(R.string.settings_rest_beep_volume_increase),
                canDecrease = volume > RestTimerOptions.MIN_BEEP_VOLUME,
                canIncrease = volume < RestTimerOptions.MAX_BEEP_VOLUME,
                onDecrease = { actions.onRestBeepVolumeChange(volume - RestTimerOptions.BEEP_VOLUME_STEP) },
                onIncrease = { actions.onRestBeepVolumeChange(volume + RestTimerOptions.BEEP_VOLUME_STEP) },
            ),
        enabled = options.beep,
        disabledReason = stringResource(R.string.settings_rest_beep_volume_disabled),
    )
}

<<<<<<< HEAD
/** The section "Calendar" (PRG-05): what the month grid and the list show. */
@Composable
internal fun CalendarSection(
    options: CalendarDisplayOptions,
    actions: SettingsActions,
) {
    SectionHeader(stringResource(R.string.settings_calendar_header))
    SwitchRow(
        title = stringResource(R.string.settings_calendar_one_dot),
        summary = stringResource(R.string.settings_calendar_one_dot_summary),
        checked = options.oneDot,
        onCheckedChange = actions.onCalendarOneDotChange,
    )
    SwitchRow(
        title = stringResource(R.string.settings_calendar_list_dots),
        checked = options.listShowDots,
        onCheckedChange = actions.onCalendarListDotsChange,
    )
    SwitchRow(
        title = stringResource(R.string.settings_calendar_list_names),
        checked = options.listShowCategoryNames,
        onCheckedChange = actions.onCalendarListCategoryNamesChange,
    )
    SwitchRow(
        title = stringResource(R.string.settings_calendar_list_sets),
        checked = options.listShowSets,
        onCheckedChange = actions.onCalendarListSetsChange,
    )
}

/**
 * The section "Exercises" (EXR-01, EXR-03): the picker's usage line and category order. The graph options are in the
 * Graph tab's options menu (UI-06) and nowhere else.
 */
||||||| 657689c7
/** The section "Calendar" (PRG-05): what the month grid and the list show. */
@Composable
internal fun CalendarSection(
    options: CalendarDisplayOptions,
    actions: SettingsActions,
) {
    SectionHeader(stringResource(R.string.settings_calendar_header))
    SwitchRow(
        title = stringResource(R.string.settings_calendar_one_dot),
        summary = stringResource(R.string.settings_calendar_one_dot_summary),
        checked = options.oneDot,
        onCheckedChange = actions.onCalendarOneDotChange,
    )
    SwitchRow(
        title = stringResource(R.string.settings_calendar_list_dots),
        checked = options.listShowDots,
        onCheckedChange = actions.onCalendarListDotsChange,
    )
    SwitchRow(
        title = stringResource(R.string.settings_calendar_list_names),
        checked = options.listShowCategoryNames,
        onCheckedChange = actions.onCalendarListCategoryNamesChange,
    )
    SwitchRow(
        title = stringResource(R.string.settings_calendar_list_sets),
        checked = options.listShowSets,
        onCheckedChange = actions.onCalendarListSetsChange,
    )
}

/** The section "Exercises" (EXR-01, EXR-03, PRG-03): the picker's usage line, category order and graph options. */
=======
/** The section "Exercises" (EXR-01, EXR-03, PRG-03): the picker's usage line, category order and graph options. */
>>>>>>> origin/main
@Composable
internal fun ExercisesSection(
    state: ExerciseSettingsUi,
    actions: SettingsActions,
) {
    SectionHeader(stringResource(R.string.settings_exercises_header))
    SwitchRow(
        title = stringResource(R.string.settings_picker_usage),
        summary = stringResource(R.string.settings_picker_usage_summary),
        checked = state.showUsage,
        onCheckedChange = actions.onShowUsageChange,
    )
    ChoiceRow(
        title = stringResource(R.string.settings_category_order),
        choices =
            CategoryOrder.entries.map {
                Choice(
                    it,
                    stringResource(
                        if (it == CategoryOrder.ALPHABETICAL) {
                            R.string.settings_category_order_alphabetical
                        } else {
                            R.string.settings_category_order_custom
                        },
                    ),
                )
            },
        selected = state.categoryOrder,
        onSelect = actions.onCategoryOrderChange,
    )
}

/** The section "Data": the screens for backup, export and deleting history, reached through navigation keys. */
@Composable
internal fun DataSection(actions: SettingsActions) {
    SectionHeader(stringResource(R.string.settings_data_header))
    LinkRow(title = stringResource(R.string.settings_backup), onClick = actions.onBackupClick)
    LinkRow(
        title = stringResource(R.string.settings_automatic_backup),
        summary = stringResource(R.string.settings_automatic_backup_summary),
        onClick = actions.onBackupClick,
    )
    LinkRow(title = stringResource(R.string.settings_export), onClick = actions.onExportClick)
    LinkRow(title = stringResource(R.string.settings_delete_history), onClick = actions.onDeleteHistoryClick)
}
