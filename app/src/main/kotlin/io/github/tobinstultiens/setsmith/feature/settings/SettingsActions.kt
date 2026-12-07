package io.github.tobinstultiens.setsmith.feature.settings

import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.SetsShown
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart

/** Everything the settings screen can report, one callback per option; the defaults do nothing (previews, tests). */
data class SettingsActions(
    val onThemeChange: (ThemeMode) -> Unit = {},
    val onUnitSystemChange: (UnitSystem) -> Unit = {},
    val onWeekStartChange: (WeekStart?) -> Unit = {},
    val onWeightIncrementChange: (Double?) -> Unit = {},
    val onDefaultBarWeightChange: (Double?) -> Unit = {},
    val onPlatesClick: () -> Unit = {},
    val onKeepScreenOnChange: (Boolean) -> Unit = {},
    val onConfirmBeforeExitChange: (Boolean) -> Unit = {},
    val onMaxSetsChange: (Int?) -> Unit = {},
    val onSetsShownChange: (SetsShown) -> Unit = {},
    val onShowCategoryNameChange: (Boolean) -> Unit = {},
    val onShowCategoryColorChange: (Boolean) -> Unit = {},
    val onMarkSetsCompleteChange: (Boolean) -> Unit = {},
    val onAutoSelectNextSetChange: (Boolean) -> Unit = {},
    val onSkipEmptyDaysChange: (Boolean) -> Unit = {},
    val onTrackRecordsChange: (Boolean) -> Unit = {},
    val onTrackEffortChange: (Boolean) -> Unit = {},
    val onDropStepsChange: (List<Int>) -> Unit = {},
    val onSuggestNextWeightChange: (Boolean) -> Unit = {},
    val onRepCapChange: (Int) -> Unit = {},
    val onRecalculateClick: () -> Unit = {},
    val onShareIncludeVolumeChange: (Boolean) -> Unit = {},
    val onShareIncludeSetCountsChange: (Boolean) -> Unit = {},
    val onShowUsageChange: (Boolean) -> Unit = {},
    val onCategoryOrderChange: (CategoryOrder) -> Unit = {},
    val onBackupClick: () -> Unit = {},
    val onExportClick: () -> Unit = {},
    val onDeleteHistoryClick: () -> Unit = {},
)

/** The screen's callbacks wired to the ViewModel; the three Data rows and the Plates row go to the navigation. */
internal fun settingsActions(
    viewModel: SettingsViewModel,
    onBackupClick: () -> Unit,
    onExportClick: () -> Unit,
    onDeleteHistoryClick: () -> Unit,
    onPlatesClick: () -> Unit,
) = SettingsActions(
    onThemeChange = viewModel::onThemeChange,
    onUnitSystemChange = viewModel::onUnitSystemChange,
    onWeekStartChange = viewModel::onWeekStartChange,
    onWeightIncrementChange = viewModel::onWeightIncrementChange,
    onDefaultBarWeightChange = viewModel::onDefaultBarWeightChange,
    onPlatesClick = onPlatesClick,
    onKeepScreenOnChange = viewModel::onKeepScreenOnChange,
    onConfirmBeforeExitChange = viewModel::onConfirmBeforeExitChange,
    onMaxSetsChange = viewModel::onMaxSetsChange,
    onSetsShownChange = viewModel::onSetsShownChange,
    onShowCategoryNameChange = viewModel::onShowCategoryNameChange,
    onShowCategoryColorChange = viewModel::onShowCategoryColorChange,
    onMarkSetsCompleteChange = viewModel::onMarkSetsCompleteChange,
    onAutoSelectNextSetChange = viewModel::onAutoSelectNextSetChange,
    onSkipEmptyDaysChange = viewModel::onSkipEmptyDaysChange,
    onTrackRecordsChange = viewModel::onTrackRecordsChange,
    onTrackEffortChange = viewModel::onTrackEffortChange,
    onDropStepsChange = viewModel::onDropStepsChange,
    onSuggestNextWeightChange = viewModel::onSuggestNextWeightChange,
    onRepCapChange = viewModel::onRepCapChange,
    onRecalculateClick = viewModel::onRecalculateClick,
    onShareIncludeVolumeChange = viewModel::onShareIncludeVolumeChange,
    onShareIncludeSetCountsChange = viewModel::onShareIncludeSetCountsChange,
    onShowUsageChange = viewModel::onShowUsageChange,
    onCategoryOrderChange = viewModel::onCategoryOrderChange,
    onBackupClick = onBackupClick,
    onExportClick = onExportClick,
    onDeleteHistoryClick = onDeleteHistoryClick,
)
