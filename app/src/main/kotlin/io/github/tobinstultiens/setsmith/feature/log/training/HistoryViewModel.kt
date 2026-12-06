package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.DropChains
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCounting
import io.github.tobinstultiens.setsmith.core.domain.calc.SetDetails
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTotals
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWorkout
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopySetsUseCase
import io.github.tobinstultiens.setsmith.navigation.ExerciseTabsKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDate

/**
 * Drives the History tab of the training screen of one exercise (PRG-01). The history is read in pages of
 * [PAGE_SIZE] workouts by date; more pages are loaded as the list is scrolled to its end. Which sets are selected,
 * whether selecting, which date's totals and which set's details are open, and how many workouts are loaded are
 * kept in [SavedStateHandle], so they survive rotation and the app being killed. The pages themselves are read
 * again from the database whenever the tab is shown ([onShown]), so a set added or changed in the Track tab
 * appears at once.
 */
@HiltViewModel(assistedFactory = HistoryViewModel.Factory::class)
class HistoryViewModel
    @AssistedInject
    constructor(
        @Assisted key: ExerciseTabsKey,
        private val savedState: SavedStateHandle,
        settings: SettingsRepository,
        private val history: ExerciseHistoryRepository,
        private val exercises: ExerciseRepository,
        private val copySets: CopySetsUseCase,
        private val currentDate: CurrentDate = CurrentDate(Clock.systemDefaultZone()),
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(key: ExerciseTabsKey): HistoryViewModel
        }

        private val exerciseId = key.exerciseId

        // Null in the exercise overview: nothing is copied or edited there.
        private val copyDate = key.day?.let(LocalDate::parse)

        private val pages = MutableStateFlow(Pages())
        private val exit = MutableStateFlow<HistoryExit?>(null)
        private val loadLock = Mutex()

        private val isSelecting = savedState.getStateFlow(KEY_SELECTING, false)
        private val selectedIds = savedState.getStateFlow(KEY_SELECTED, arrayListOf<Long>())
        private val totalsDate = savedState.getStateFlow<String?>(KEY_TOTALS_DATE, null)
        private val detailsSetId = savedState.getStateFlow<Long?>(KEY_DETAILS_SET, null)

        private val unitSystem = settings.unitSystem.stateIn(viewModelScope, SharingStarted.Eagerly, UnitSystem.Default)

        // What the rows show: the trophy ("Track personal records") and the effort marker ("Track effort", EFF-02).
        private val display =
            combine(settings.trackPersonalRecords, settings.trackEffort, ::Pair)
                .stateIn(viewModelScope, SharingStarted.Eagerly, true to true)

        // True from the tap that starts a copy until it has finished: a second tap in between does nothing.
        private var isCopying = false

        val uiState: StateFlow<HistoryUiState> =
            combine(
                combine(pages, exercises.observeExercises(), unitSystem, ::Triple),
                combine(isSelecting, selectedIds, totalsDate, detailsSetId, ::Open),
                combine(exit, display, ::Pair),
            ) { (loaded, allExercises, appSystem), open, (pendingExit, shown) ->
                stateFor(
                    loaded,
                    allExercises.firstOrNull { it.id == exerciseId },
                    appSystem,
                    open,
                    pendingExit,
                    shown,
                )
            }.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                HistoryUiState(copyDate = copyDate),
            )

        private fun stateFor(
            loaded: Pages,
            exercise: Exercise?,
            appSystem: UnitSystem,
            open: Open,
            pendingExit: HistoryExit?,
            shown: Pair<Boolean, Boolean>,
        ): HistoryUiState {
            val type = exercise?.type
            // Weights are shown in the exercise's own unit, resolved in the one place all screens use; the pace of a
            // distance entered in m or ft follows the app's unit system.
            val units = WeightUnitRules.resolve(exercise?.weightUnit ?: ExerciseWeightUnit.APP_DEFAULT, appSystem)
            val days =
                loaded.days.map { workout ->
                    val totals =
                        type?.let { WorkoutTotals.of(it, workout.sets) }
                            ?: WorkoutTotals(SetCounting.count(workout.sets))
                    HistoryDay(workout.date, numbered(workout), totals)
                }
            val allIds = days.flatMap { day -> day.sets.map { it.set.id } }.toSet()
            val totals =
                loaded.days
                    .firstOrNull { it.date.toString() == open.totalsDate }
                    ?.takeIf { type != null }
                    ?.let { HistoryTotals(it.date, WorkoutTotals.of(type!!, it.sets)) }
            val details =
                days.firstNotNullOfOrNull { day ->
                    day.sets.firstOrNull { it.set.id == open.detailsSetId }?.takeIf { type != null }?.let {
                        HistoryDetails(day.date, it.number, it.set, SetDetails.of(type!!, it.set, appSystem))
                    }
                }
            return HistoryUiState(
                isLoading = !loaded.isLoaded || exercise == null,
                exerciseType = type,
                unitSystem = units,
                days = days,
                isLoadingMore = loaded.isLoadingMore,
                endReached = loaded.endReached,
                isSelecting = open.isSelecting,
                selectedSetIds = open.selectedIds.filter { it in allIds }.toSet(),
                totals = totals,
                details = details,
                copyDate = copyDate,
                exit = pendingExit,
                showRecords = shown.first,
                showEffort = shown.second,
                currentYear = currentDate().year,
            )
        }

        // A set and its drops are numbered as one set, the drops directly under it (EFF-03).
        private fun numbered(workout: ExerciseWorkout) = DropChains.numbered(workout.sets)

        /**
         * The tab is shown: reads the pages again, as many workouts as are loaded (at least one page, and after the
         * app was restored as many as were loaded before), so changes made in the Track tab show up.
         */
        fun onShown() {
            viewModelScope.launch {
                loadLock.withLock {
                    val limit = maxOf(PAGE_SIZE, pages.value.days.size, savedState[KEY_LOADED_DAYS] ?: 0)
                    val days = history.getHistoryPage(exerciseId, null, limit)
                    pages.value = Pages(days = days, isLoaded = true, endReached = days.size < limit)
                    savedState[KEY_LOADED_DAYS] = days.size
                }
            }
        }

        /** The list was scrolled near its end: loads the next page, unless it is loading or the end was reached. */
        fun onLoadMore() {
            if (loadLock.isLocked) return
            viewModelScope.launch {
                loadLock.withLock {
                    val current = pages.value
                    val last = current.days.lastOrNull()
                    if (!current.isLoaded || current.endReached || last == null) return@withLock
                    pages.update { it.copy(isLoadingMore = true) }
                    val next = history.getHistoryPage(exerciseId, last.date, PAGE_SIZE)
                    pages.update {
                        Pages(
                            days = it.days + next,
                            isLoaded = true,
                            endReached = next.size < PAGE_SIZE,
                        )
                    }
                    savedState[KEY_LOADED_DAYS] = pages.value.days.size
                }
            }
        }

        /** Opens the totals of the workout of [date], or closes them if they are open. */
        fun onDateClick(date: LocalDate) {
            val text = date.toString()
            savedState[KEY_TOTALS_DATE] = if (totalsDate.value == text) null else text
        }

        /**
         * While selecting, selects or deselects the set (a drop: its set, which takes its drops along, EFF-03);
         * otherwise opens its details, or closes them if open.
         */
        fun onSetClick(setId: Long) {
            if (isSelecting.value) {
                toggleSelected(setId)
            } else {
                savedState[KEY_DETAILS_SET] = if (detailsSetId.value == setId) null else setId
            }
        }

        /**
         * Pressing and holding a set (or TalkBack's "Select"): starts selecting sets to copy with this one selected
         * (closing the details), or, while selecting, selects or deselects it. Does nothing in the read-only exercise
         * overview.
         */
        fun onSetLongClick(setId: Long) {
            if (copyDate == null) return
            if (isSelecting.value) {
                toggleSelected(setId)
            } else {
                savedState[KEY_SELECTING] = true
                savedState[KEY_SELECTED] = arrayListOf(chainHead(setId))
                savedState[KEY_DETAILS_SET] = null
            }
        }

        // Deselecting the last set ends the selection, as on the home screen. A drop is selected with its set.
        private fun toggleSelected(id: Long) {
            val setId = chainHead(id)
            val selected = selectedIds.value
            val next = if (setId in selected) selected - setId else selected + setId
            savedState[KEY_SELECTED] = ArrayList(next)
            if (next.isEmpty()) savedState[KEY_SELECTING] = false
        }

        /** The set whose chain [setId] belongs to: the set itself, or the set of a drop (EFF-03). */
        private fun chainHead(setId: Long): Long {
            val day =
                pages.value.days
                    .firstOrNull { day -> day.sets.any { it.id == setId } }
                    ?.sets
                    .orEmpty()
            return DropChains.dropParentFor(day.firstOrNull { it.id == setId }, day)?.id ?: setId
        }

        fun onDetailsDismiss() {
            savedState[KEY_DETAILS_SET] = null
        }

        /** Stops selecting (the close button, Back) and forgets the selection; nothing is copied. */
        fun onSelectionCancel() {
            savedState[KEY_SELECTING] = false
            savedState[KEY_SELECTED] = arrayListOf<Long>()
        }

        /**
         * Copies the selected sets to the day of the training screen (values only) and asks to show the Track tab.
         * While a copy is running a second tap does nothing, so the sets are never copied twice.
         */
        fun onCopyClick() {
            // A selected set takes its drops along (EFF-03).
            val ids = DropChains.followHeads(selectedIds.value, allSets())
            copy(allSets().filter { it.id in ids }) {
                savedState[KEY_SELECTING] = false
                savedState[KEY_SELECTED] = arrayListOf<Long>()
            }
        }

        /** "Copy sets" of a day's totals: copies all of that day's sets the same way as [onCopyClick]. */
        fun onCopyDayClick(date: LocalDate) {
            val sets =
                pages.value.days
                    .firstOrNull { it.date == date }
                    ?.sets
                    .orEmpty()
            copy(sets) { savedState[KEY_TOTALS_DATE] = null }
        }

        /**
         * "Copy" of a set's details: copies that set's chain the same way as [onCopyClick] (EFF-03): a set with its
         * drops, and for a drop its set with all of that set's drops, since a drop never exists without its set.
         */
        fun onCopySetClick(setId: Long) {
            val day =
                pages.value.days
                    .firstOrNull { workout -> workout.sets.any { it.id == setId } }
                    ?.sets
                    .orEmpty()
            val head = DropChains.dropParentFor(day.firstOrNull { it.id == setId }, day) ?: return
            val ids = DropChains.followHeads(listOf(head.id), day)
            copy(day.filter { it.id in ids }) { savedState[KEY_DETAILS_SET] = null }
        }

        private fun allSets() = pages.value.days.flatMap { it.sets }

        // The one copy of this tab: the same use case, target and result for a selection, a day and a set.
        private fun copy(
            sets: List<WorkoutSet>,
            onCopied: () -> Unit,
        ) {
            val target = copyDate ?: return
            if (sets.isEmpty() || isCopying) return
            isCopying = true
            viewModelScope.launch {
                try {
                    val exercise = exercises.getExercise(exerciseId) ?: return@launch
                    // Nothing stored (every set refused by the save rule): no success, the tab stays as it is.
                    if (copySets(exercise, sets, target) == 0) return@launch
                    onCopied()
                    exit.value = HistoryExit.ShowTrack
                } finally {
                    isCopying = false
                }
            }
        }

        /** Asks to open set [setId] for editing on its own day. Does nothing in the read-only exercise overview. */
        fun onEditClick(setId: Long) {
            if (copyDate == null) return
            val day = pages.value.days.firstOrNull { workout -> workout.sets.any { it.id == setId } } ?: return
            savedState[KEY_DETAILS_SET] = null
            exit.value = HistoryExit.EditSet(day.date, setId)
        }

        /** The screen has done what [HistoryUiState.exit] asked for. */
        fun onExitHandled() {
            exit.value = null
        }

        private data class Pages(
            val days: List<ExerciseWorkout> = emptyList(),
            val isLoaded: Boolean = false,
            val isLoadingMore: Boolean = false,
            val endReached: Boolean = false,
        )

        private data class Open(
            val isSelecting: Boolean,
            val selectedIds: List<Long>,
            val totalsDate: String?,
            val detailsSetId: Long?,
        )

        companion object {
            /** Workouts (days) per page. */
            const val PAGE_SIZE = 30
            private const val STOP_TIMEOUT_MILLIS = 5_000L
            private const val KEY_LOADED_DAYS = "historyLoadedDays"
            private const val KEY_SELECTING = "historySelecting"
            private const val KEY_SELECTED = "historySelected"
            private const val KEY_TOTALS_DATE = "historyTotalsDate"
            private const val KEY_DETAILS_SET = "historyDetailsSet"
        }
    }
