package io.github.tobinstultiens.setsmith.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader

/**
 * The section "Exercises" (EXR-01, EXR-03): the picker's usage line and category order. The graph options are in the
 * Graph tab's options menu (UI-06) and nowhere else.
 */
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
