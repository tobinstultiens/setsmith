package io.github.tobinstultiens.setsmith.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.BarWeight
import io.github.tobinstultiens.setsmith.core.domain.model.DropSteps
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.HomeDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.RecordRepCap
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.SetsShown
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.core.domain.settings.WeightIncrement
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.usecase.RebuildPersonalRecordsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SetCategoryOrderUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The settings screen (SET-01). Every change is written to the settings at once; the screen shows what is stored, so
 * an option that is changed elsewhere shows here without a reload. Numbers are checked by the domain's rules and
 * ignored when they fail; the screen shows the error for the field being typed in.
 */
@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val settings: SettingsRepository,
        private val rebuildRecords: RebuildPersonalRecordsUseCase,
        private val setCategoryOrder: SetCategoryOrderUseCase,
    ) : ViewModel() {
        private val recalculation = MutableStateFlow<Recalculation>(Recalculation.Idle)

        val uiState: StateFlow<SettingsUiState> =
            combine(
                combine(general(), workout(), ::Pair),
                combine(settings.homeDisplayOptions, settings.workoutShareOptions, ::Pair),
                exercisesSettings(),
            ) { (general, workout), (home, share), exercises ->
                SettingsUiState(general, home, share, workout, exercises)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SettingsUiState())

        @OptIn(ExperimentalCoroutinesApi::class)
        private fun general(): Flow<GeneralSettingsUi> =
            combine(
                combine(settings.themeMode, settings.unitSystem, ::Pair),
                combine(settings.weekStartChoice, settings.deviceWeekStart, ::Pair),
                settings.unitSystem.flatMapLatest {
                    combine(settings.weightIncrement(it), settings.defaultBarWeight(it), ::Pair)
                },
                combine(settings.keepScreenOn, settings.confirmBeforeExit, ::Pair),
            ) { (theme, unit), (choice, phone), (increment, bar), (keepOn, confirm) ->
                GeneralSettingsUi(theme, unit, choice, phone, increment, keepOn, confirm, defaultBarWeight = bar)
            }

        private fun workout(): Flow<WorkoutSettingsUi> =
            combine(
                combine(settings.markSetsComplete, settings.autoSelectNextSet, settings.skipEmptyDays, ::Triple),
                combine(settings.trackPersonalRecords, settings.recordRepCap, ::Pair),
                combine(settings.trackEffort, settings.dropSteps, settings.suggestNextWeight, ::Triple),
                recalculation,
            ) {
                (markComplete, autoSelect, skipEmpty),
                (track, repCap),
                (trackEffort, dropSteps, suggest),
                recalculated,
                ->
                WorkoutSettingsUi(
                    markSetsComplete = markComplete,
                    autoSelectNextSet = autoSelect,
                    skipEmptyDays = skipEmpty,
                    trackRecords = track,
                    trackEffort = trackEffort,
                    dropSteps = dropSteps,
                    suggestNextWeight = suggest,
                    repCap = repCap,
                    recalculation = recalculated,
                )
            }

        private fun exercisesSettings(): Flow<ExerciseSettingsUi> =
            combine(
                settings.showExerciseUsage,
                settings.categoryOrder,
                ::ExerciseSettingsUi,
            )

        fun onThemeChange(mode: ThemeMode) {
            viewModelScope.launch { settings.setThemeMode(mode) }
        }

        /** Only the choice is stored: no logged value is converted or rewritten (they stay kilograms and metres). */
        fun onUnitSystemChange(unitSystem: UnitSystem) {
            viewModelScope.launch { settings.setUnitSystem(unitSystem) }
        }

        /** A day, or null for "Phone default". */
        fun onWeekStartChange(choice: WeekStart?) {
            viewModelScope.launch { settings.setWeekStart(choice) }
        }

        /**
         * The default weight increment was typed in the weight unit now shown. Stored when [WeightIncrement.isValid]
         * accepts it; otherwise nothing is stored (the screen shows the error while it is typed).
         */
        fun onWeightIncrementChange(increment: Double?) {
            if (!WeightIncrement.isValid(increment)) return
            viewModelScope.launch {
                settings.setWeightIncrement(settings.unitSystem.first(), checkNotNull(increment))
            }
        }

        /**
         * The default bar weight of the plate calculator (TLS-03) was typed in the weight unit now shown. Stored when
         * [BarWeight.isValid] accepts it; otherwise nothing is stored (the screen shows the error while it is typed).
         */
        fun onDefaultBarWeightChange(weight: Double?) {
            if (!BarWeight.isValid(weight)) return
            viewModelScope.launch {
                settings.setDefaultBarWeight(settings.unitSystem.first(), checkNotNull(weight))
            }
        }

        fun onKeepScreenOnChange(keep: Boolean) {
            viewModelScope.launch { settings.setKeepScreenOn(keep) }
        }

        fun onConfirmBeforeExitChange(confirm: Boolean) {
            viewModelScope.launch { settings.setConfirmBeforeExit(confirm) }
        }

        fun onMaxSetsChange(maxSets: Int?) = changeHome { it.copy(maxSets = maxSets) }

        fun onSetsShownChange(setsShown: SetsShown) = changeHome { it.copy(setsShown = setsShown) }

        fun onShowCategoryNameChange(show: Boolean) = changeHome { it.copy(showCategoryName = show) }

        fun onShowCategoryColorChange(show: Boolean) = changeHome { it.copy(showCategoryColor = show) }

        private fun changeHome(change: (HomeDisplayOptions) -> HomeDisplayOptions) {
            viewModelScope.launch { settings.setHomeDisplayOptions(change(settings.homeDisplayOptions.first())) }
        }

        fun onMarkSetsCompleteChange(enabled: Boolean) {
            viewModelScope.launch { settings.setMarkSetsComplete(enabled) }
        }

        fun onAutoSelectNextSetChange(enabled: Boolean) {
            viewModelScope.launch { settings.setAutoSelectNextSet(enabled) }
        }

        fun onSkipEmptyDaysChange(skip: Boolean) {
            viewModelScope.launch { settings.setSkipEmptyDays(skip) }
        }

        /** "Track personal records" was switched; the stored marks are kept up to date either way. */
        fun onTrackRecordsChange(track: Boolean) {
            viewModelScope.launch { settings.setTrackPersonalRecords(track) }
        }

        /** "Track effort" was switched (EFF-02): off hides the effort row and markers; stored efforts stay. */
        fun onTrackEffortChange(track: Boolean) {
            viewModelScope.launch { settings.setTrackEffort(track) }
        }

        /** "Suggest the next weight" (EFF-05) was switched to [suggest]. */
        fun onSuggestNextWeightChange(suggest: Boolean) {
            viewModelScope.launch { settings.setSuggestNextWeight(suggest) }
        }

        /** "Drop steps" (EFF-03) were changed to [percents]; a list [DropSteps.of] refuses is ignored. */
        fun onDropStepsChange(percents: List<Int>) {
            val steps = DropSteps.of(percents) ?: return
            viewModelScope.launch { settings.setDropSteps(steps) }
        }

        /** The rep cap of the estimated 1RM changed to [cap]; a value [RecordRepCap] refuses is ignored. */
        fun onRepCapChange(cap: Int) {
            if (!RecordRepCap.isValid(cap)) return
            viewModelScope.launch { settings.setRecordRepCap(cap) }
        }

        /**
         * Rebuilds the record marks of every exercise; the state says when it is done. A second tap while it runs
         * does nothing.
         */
        fun onRecalculateClick() {
            if (recalculation.value == Recalculation.Running) return
            recalculation.value = Recalculation.Running
            viewModelScope.launch {
                val changed =
                    try {
                        rebuildRecords.forAllExercises()
                    } finally {
                        if (recalculation.value == Recalculation.Running) recalculation.value = Recalculation.Idle
                    }
                recalculation.value = Recalculation.Done(changed)
            }
        }

        fun onShowUsageChange(show: Boolean) {
            viewModelScope.launch { settings.setShowExerciseUsage(show) }
        }

        fun onShareIncludeVolumeChange(include: Boolean) = changeShare { it.copy(includeVolume = include) }

        fun onShareIncludeSetCountsChange(include: Boolean) = changeShare { it.copy(includeSetCounts = include) }

        private fun changeShare(change: (WorkoutShareOptions) -> WorkoutShareOptions) {
            viewModelScope.launch { settings.setWorkoutShareOptions(change(settings.workoutShareOptions.first())) }
        }

        fun onCategoryOrderChange(order: CategoryOrder) {
            viewModelScope.launch { setCategoryOrder(order) }
        }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
