package io.github.tobinstultiens.setsmith.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.settings.HomeDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.RecordRepCap
import io.github.tobinstultiens.setsmith.core.domain.settings.SetsShown
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader

/** The section "Home screen": how a day's workout is listed (LOG-01) and what "Share workout" adds (LOG-08). */
@Composable
internal fun HomeSection(
    options: HomeDisplayOptions,
    share: WorkoutShareOptions,
    actions: SettingsActions,
) {
    SectionHeader(stringResource(R.string.settings_home_header))
    val all = stringResource(R.string.settings_home_max_sets_all)
    ChoiceRow(
        title = stringResource(R.string.settings_home_max_sets),
        choices =
            listOf(Choice<Int?>(null, all)) +
                (1..HomeDisplayOptions.MAX_SETS_LIMIT).map { count ->
                    Choice(count, pluralStringResource(R.plurals.settings_home_max_sets_value, count, count))
                },
        selected = options.maxSets,
        onSelect = actions.onMaxSetsChange,
    )
    ChoiceRow(
        title = stringResource(R.string.settings_home_sets_shown),
        choices = SetsShown.entries.map { Choice(it, stringResource(it.label())) },
        selected = options.setsShown,
        onSelect = actions.onSetsShownChange,
        enabled = options.maxSets != null,
        disabledReason = stringResource(R.string.settings_home_sets_shown_disabled),
    )
    SwitchRow(
        title = stringResource(R.string.settings_home_category_name),
        checked = options.showCategoryName,
        onCheckedChange = actions.onShowCategoryNameChange,
    )
    SwitchRow(
        title = stringResource(R.string.settings_home_category_color),
        checked = options.showCategoryColor,
        onCheckedChange = actions.onShowCategoryColorChange,
    )
    SwitchRow(
        title = stringResource(R.string.settings_share_volume),
        summary = stringResource(R.string.settings_share_volume_summary),
        checked = share.includeVolume,
        onCheckedChange = actions.onShareIncludeVolumeChange,
    )
    SwitchRow(
        title = stringResource(R.string.settings_share_set_counts),
        summary = stringResource(R.string.settings_share_set_counts_summary),
        checked = share.includeSetCounts,
        onCheckedChange = actions.onShareIncludeSetCountsChange,
    )
}

/**
 * The section "Workout": ticking sets, empty days, effort (EFF-02), drop steps (EFF-03), the weight suggestion (EFF-05)
 * and personal records. The workout timer's options
 * are in its own sheet on Home and nowhere else.
 */
@Composable
internal fun WorkoutSection(
    state: WorkoutSettingsUi,
    actions: SettingsActions,
) {
    SectionHeader(stringResource(R.string.settings_workout_header))
    SwitchRow(
        title = stringResource(R.string.settings_mark_sets_complete),
        summary = stringResource(R.string.settings_mark_sets_complete_summary),
        checked = state.markSetsComplete,
        onCheckedChange = actions.onMarkSetsCompleteChange,
    )
    // Only used while sets can be ticked; the stored choice is kept while it is off.
    SwitchRow(
        title = stringResource(R.string.settings_auto_select_next_set),
        summary = stringResource(R.string.settings_auto_select_next_set_summary),
        checked = state.autoSelectNextSet,
        onCheckedChange = actions.onAutoSelectNextSetChange,
        enabled = state.markSetsComplete,
        disabledReason = stringResource(R.string.settings_needs_mark_sets_complete),
    )
    SwitchRow(
        title = stringResource(R.string.settings_skip_empty_days),
        summary = stringResource(R.string.settings_skip_empty_days_summary),
        checked = state.skipEmptyDays,
        onCheckedChange = actions.onSkipEmptyDaysChange,
    )
    SwitchRow(
        title = stringResource(R.string.settings_track_effort),
        summary = stringResource(R.string.settings_track_effort_summary),
        checked = state.trackEffort,
        onCheckedChange = actions.onTrackEffortChange,
    )
    DropStepsRow(state.dropSteps, actions.onDropStepsChange)
    SwitchRow(
        title = stringResource(R.string.settings_suggest_next_weight),
        summary = stringResource(R.string.settings_suggest_next_weight_summary),
        checked = state.suggestNextWeight,
        onCheckedChange = actions.onSuggestNextWeightChange,
    )
    SwitchRow(
        title = stringResource(R.string.settings_track_records),
        summary = stringResource(R.string.settings_track_records_summary),
        checked = state.trackRecords,
        onCheckedChange = actions.onTrackRecordsChange,
    )
    val cap = state.repCap
    StepperRow(
        title = stringResource(R.string.settings_rep_cap),
        value = pluralStringResource(R.plurals.settings_rep_cap_value, cap, cap),
        stepper =
            Stepper(
                decreaseLabel = stringResource(R.string.settings_rep_cap_decrease),
                increaseLabel = stringResource(R.string.settings_rep_cap_increase),
                canDecrease = cap > RecordRepCap.MIN,
                canIncrease = cap < RecordRepCap.MAX,
                onDecrease = { actions.onRepCapChange(cap - 1) },
                onIncrease = { actions.onRepCapChange(cap + 1) },
            ),
    )
    RecalculateRow(state.recalculation, actions.onRecalculateClick)
}

@Composable
private fun RecalculateRow(
    recalculation: Recalculation,
    onClick: () -> Unit,
) {
    LinkRow(
        title = stringResource(R.string.settings_recalculate_records),
        onClick = onClick,
        enabled = recalculation != Recalculation.Running,
        summary =
            when (recalculation) {
                Recalculation.Idle -> {
                    stringResource(R.string.settings_recalculate_records_summary)
                }

                Recalculation.Running -> {
                    stringResource(R.string.settings_recalculating_records)
                }

                is Recalculation.Done -> {
                    stringResource(R.string.settings_recalculated_records, recalculation.changedMarks)
                }
            },
    )
}

private fun SetsShown.label(): Int =
    when (this) {
        SetsShown.FIRST -> R.string.settings_home_sets_first
        SetsShown.LAST -> R.string.settings_home_sets_last
    }
