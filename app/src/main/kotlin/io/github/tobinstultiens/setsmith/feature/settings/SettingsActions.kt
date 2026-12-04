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
    val onWeekStartChange: (WeekStart) -> Unit = {},
    val onWeightIncrementChange: (Double?) -> Unit = {},
    val onKeepScreenOnChange: (Boolean) -> Unit = {},
    val onConfirmBeforeExitChange: (Boolean) -> Unit = {},
    val onMaxSetsChange: (Int?) -> Unit = {},
    val onSetsShownChange: (SetsShown) -> Unit = {},
    val onShowCategoryNameChange: (Boolean) -> Unit = {},
    val onShowCategoryColorChange: (Boolean) -> Unit = {},
    val onMarkSetsCompleteChange: (Boolean) -> Unit = {},
    val onAutoSelectNextSetChange: (Boolean) -> Unit = {},
    val onSkipEmptyDaysChange: (Boolean) -> Unit = {},
    val onTimerAutoStartChange: (Boolean) -> Unit = {},
    val onTimerAutoStopChange: (Boolean) -> Unit = {},
    val onTrackRecordsChange: (Boolean) -> Unit = {},
    val onRepCapChange: (Int) -> Unit = {},
    val onRecalculateClick: () -> Unit = {},
    val onRestAutoStartChange: (Boolean) -> Unit = {},
    val onRestVibrateChange: (Boolean) -> Unit = {},
    val onRestBeepChange: (Boolean) -> Unit = {},
    val onRestBeepVolumeChange: (Int) -> Unit = {},
    val onCalendarOneDotChange: (Boolean) -> Unit = {},
    val onCalendarListDotsChange: (Boolean) -> Unit = {},
    val onCalendarListCategoryNamesChange: (Boolean) -> Unit = {},
    val onCalendarListSetsChange: (Boolean) -> Unit = {},
    val onShowUsageChange: (Boolean) -> Unit = {},
    val onCategoryOrderChange: (CategoryOrder) -> Unit = {},
    val onBackupClick: () -> Unit = {},
    val onExportClick: () -> Unit = {},
    val onDeleteHistoryClick: () -> Unit = {},
)

/** The screen's callbacks wired to the ViewModel; the three Data rows go to the navigation. */
internal fun settingsActions(
    viewModel: SettingsViewModel,
    onBackupClick: () -> Unit,
    onExportClick: () -> Unit,
    onDeleteHistoryClick: () -> Unit,
) = SettingsActions(
    onThemeChange = viewModel::onThemeChange,
    onUnitSystemChange = viewModel::onUnitSystemChange,
    onWeekStartChange = viewModel::onWeekStartChange,
    onWeightIncrementChange = viewModel::onWeightIncrementChange,
    onKeepScreenOnChange = viewModel::onKeepScreenOnChange,
    onConfirmBeforeExitChange = viewModel::onConfirmBeforeExitChange,
    onMaxSetsChange = viewModel::onMaxSetsChange,
    onSetsShownChange = viewModel::onSetsShownChange,
    onShowCategoryNameChange = viewModel::onShowCategoryNameChange,
    onShowCategoryColorChange = viewModel::onShowCategoryColorChange,
    onMarkSetsCompleteChange = viewModel::onMarkSetsCompleteChange,
    onAutoSelectNextSetChange = viewModel::onAutoSelectNextSetChange,
    onSkipEmptyDaysChange = viewModel::onSkipEmptyDaysChange,
    onTimerAutoStartChange = viewModel::onTimerAutoStartChange,
    onTimerAutoStopChange = viewModel::onTimerAutoStopChange,
    onTrackRecordsChange = viewModel::onTrackRecordsChange,
    onRepCapChange = viewModel::onRepCapChange,
    onRecalculateClick = viewModel::onRecalculateClick,
    onRestAutoStartChange = viewModel::onRestAutoStartChange,
    onRestVibrateChange = viewModel::onRestVibrateChange,
    onRestBeepChange = viewModel::onRestBeepChange,
    onRestBeepVolumeChange = viewModel::onRestBeepVolumeChange,
    onCalendarOneDotChange = viewModel::onCalendarOneDotChange,
    onCalendarListDotsChange = viewModel::onCalendarListDotsChange,
    onCalendarListCategoryNamesChange = viewModel::onCalendarListCategoryNamesChange,
    onCalendarListSetsChange = viewModel::onCalendarListSetsChange,
    onShowUsageChange = viewModel::onShowUsageChange,
    onCategoryOrderChange = viewModel::onCategoryOrderChange,
    onBackupClick = onBackupClick,
    onExportClick = onExportClick,
    onDeleteHistoryClick = onDeleteHistoryClick,
)
