package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.CalendarFilter
import io.github.tobinstultiens.setsmith.core.domain.calc.CalendarWorkoutSteps
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryMatch
import io.github.tobinstultiens.setsmith.core.domain.calc.DayDirection
import io.github.tobinstultiens.setsmith.core.domain.calc.DropChains
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCounting
import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutDay
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutDays
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTimeRules
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.SupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRangeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarView
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.navigation.CalendarKey
import io.github.tobinstultiens.setsmith.shared.SupersetLabel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DateTimeException
import java.time.Duration
import java.time.LocalDate
import java.time.Month
import java.time.Year
import java.time.YearMonth
import javax.inject.Inject

/**
 * Drives the calendar: a month grid or a list of the workouts, with a panel for the tapped day and a filter.
 *
 * Data is read for what is visible: the shown month with its two neighbours (so swiping finds them loaded), or in
 * the list view whole years, the current one at first and one more each time "load earlier" is used. The visible
 * month, the selected day, the filter and the number of years loaded are kept in [SavedStateHandle], so they
 * survive rotation and the process being killed; the filter is not stored beyond that, so it is gone after the app
 * is closed. The display options and the week start are settings and stay.
 *
 * In picker mode ([CalendarKey.isPicker]) there is no panel and no filter; tapping a day sets
 * [CalendarUiState.pickedDate] for the route to hand on.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = CalendarViewModel.Factory::class)
class CalendarViewModel
    @AssistedInject
    constructor(
        @Assisted private val key: CalendarKey,
        private val savedState: SavedStateHandle,
        private val currentDate: CurrentDate,
        private val settings: SettingsRepository,
        private val workouts: WorkoutRepository,
        private val ranges: WorkoutRangeRepository,
        private val exercises: ExerciseRepository,
        private val categories: ObserveCategoriesInOrderUseCase,
        private val supersets: SupersetRepository,
        private val times: WorkoutTimeRepository,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(key: CalendarKey): CalendarViewModel
        }

        private val isPicker = key.isPicker

        // The calendar to browse opens with the day of its key selected, else today, so its panel is there at once.
        private val startDate: LocalDate? = key.date?.let { parseDate(it) } ?: currentDate().takeUnless { isPicker }

        private val monthState =
            savedState.getStateFlow(
                MONTH,
                (startDate?.let(YearMonth::from) ?: YearMonth.from(currentDate())).toString(),
            )
        private val selectedState = savedState.getStateFlow(SELECTED, startDate?.toString().orEmpty())
        private val listYears = savedState.getStateFlow(LIST_YEARS, 1)
        private val pickedDate = MutableStateFlow<LocalDate?>(null)

        // Bumped when the screen comes back to the foreground, which restarts the midnight timer below.
        private val foregrounds = MutableStateFlow(0)

        /** Today's date, read again at every midnight (and on every return to the foreground), as the home screen does. */
        private val today: Flow<LocalDate> =
            foregrounds
                .flatMapLatest {
                    flow {
                        while (true) {
                            emit(currentDate())
                            delay(currentDate.untilTomorrow().toMillis() + 1)
                        }
                    }
                }.distinctUntilChanged()

        private val month: Flow<YearMonth> = monthState.map { parseMonth(it) ?: YearMonth.from(currentDate()) }
        private val selected: Flow<LocalDate?> = selectedState.map { parseDate(it) }

        private val filterInput: Flow<FilterInput> =
            combine(
                combine(
                    savedState.getStateFlow(FILTER_CATEGORIES, LongArray(0)),
                    savedState.getStateFlow(FILTER_MATCH, CategoryMatch.ALL.name),
                    savedState.getStateFlow(FILTER_EXERCISE, NO_EXERCISE),
                ) { ids, match, exercise ->
                    Triple(
                        ids.toSet(),
                        CategoryMatch.entries.firstOrNull { it.name == match } ?: CategoryMatch.ALL,
                        exercise,
                    )
                },
                combine(
                    combine(
                        savedState.getStateFlow(FILTER_WEIGHT, ""),
                        savedState.getStateFlow(FILTER_WEIGHT_UNIT, ""),
                        ::Pair,
                    ),
                    savedState.getStateFlow(FILTER_REPS, ""),
                    savedState.getStateFlow(FILTER_DIALOG, false),
                    ::Triple,
                ),
            ) { (ids, match, exercise), (weight, reps, dialog) ->
                val typedIn = UnitSystem.entries.firstOrNull { it.name == weight.second }
                FilterInput(ids, match, exercise.takeIf { it != NO_EXERCISE }, weight.first, typedIn, reps, dialog)
            }

        private val loaded: Flow<Loaded> =
            combine(month, settings.calendarDisplayOptions, listYears, today) { month, options, years, today ->
                visibleRange(month, if (isPicker) CalendarView.MONTH else options.view, years, today)
            }.distinctUntilChanged()
                .flatMapLatest { range ->
                    combine(
                        ranges.observeSetsBetween(range.from, range.to),
                        exercises.observeExercises(),
                        categories(),
                    ) { sets, allExercises, ordered ->
                        Loaded(
                            days = WorkoutDays.build(sets, allExercises.associateBy { it.id }, ordered.categories),
                            exercises = allExercises,
                            categories = ordered.categories,
                            hasEarlier = range.isList && workouts.getWorkoutDates().any { it < range.from },
                        )
                    }
                }

        // Every workout day of the whole history, for the previous and next workout controls (not the picker's).
        private val allDays: Flow<List<WorkoutDay>> =
            if (isPicker) {
                flowOf(emptyList())
            } else {
                combine(
                    ranges.observeSetsBetween(EARLIEST_DATE, LATEST_DATE),
                    exercises.observeExercises(),
                    categories(),
                ) { sets, allExercises, ordered ->
                    WorkoutDays.build(sets, allExercises.associateBy { it.id }, ordered.categories)
                }
            }

        private val panel: Flow<PanelData?> =
            selected.flatMapLatest { date ->
                if (date == null || isPicker) {
                    flowOf(null)
                } else {
                    combine(
                        workouts.observeSetsOn(date),
                        combine(workouts.observeWorkoutComment(date), times.observeWorkoutTime(date), ::Pair),
                        exercises.observeExercises(),
                        categories(),
                        supersets.observeSupersetsOn(date),
                    ) { sets, (comment, time), allExercises, ordered, daySupersets ->
                        PanelData(
                            date = date,
                            day =
                                WorkoutDays
                                    .build(
                                        sets,
                                        allExercises.associateBy { it.id },
                                        ordered.categories,
                                    ).firstOrNull(),
                            comment = comment?.text,
                            duration = time?.let(WorkoutTimeRules::duration),
                            supersets = daySupersets,
                        )
                    }
                }
            }

        val uiState: StateFlow<CalendarUiState> =
            combine(
                combine(month, selected, today, pickedDate, ::Navigation),
                combine(settings.weekStart, settings.calendarDisplayOptions, settings.unitSystem, ::Preferences),
                loaded,
                combine(filterInput, allDays, ::Pair),
                panel,
            ) { navigation, preferences, loaded, (filterInput, days), panel ->
                buildState(navigation, preferences, loaded, filterInput, days, panel)
            }.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                CalendarUiState(
                    isPicker = isPicker,
                    month = parseMonth(savedState[MONTH] ?: "") ?: startMonth(),
                    today = currentDate(),
                    selectedDate = parseDate(savedState[SELECTED] ?: "") ?: startDate,
                ),
            )

        private fun startMonth() = startDate?.let(YearMonth::from) ?: YearMonth.from(currentDate())

        private fun buildState(
            navigation: Navigation,
            preferences: Preferences,
            loaded: Loaded,
            filterInput: FilterInput,
            allDays: List<WorkoutDay>,
            panel: PanelData?,
        ): CalendarUiState {
            val options = optionsOf(preferences)
            val unit = preferences.unitSystem
            val chosenExercise = filterInput.exerciseId?.let { id -> loaded.exercises.firstOrNull { it.id == id } }
            val weightUnit = chosenExercise?.let { weightUnitSystem(it, unit) } ?: unit
            val filter = filterOf(filterInput, loaded, chosenExercise, weightUnit)
            val matching = loaded.days.filter { filter.matches(it) { exercise -> weightUnitSystem(exercise, unit) } }
            val isList = options.view == CalendarView.LIST
            val anchor = Anchor(navigation.selected, navigation.today, navigation.month, isList)

            fun step(direction: DayDirection) =
                CalendarWorkoutSteps.nearest(allDays, filter, anchor.from(direction), direction) {
                    weightUnitSystem(it, unit)
                }
            return CalendarUiState(
                isPicker = isPicker,
                month = navigation.month,
                today = navigation.today,
                selectedDate = navigation.selected,
                isLoading = false,
                weekStart = preferences.weekStart,
                options = options,
                workoutCount = if (isList) matching.size else WorkoutDays.workoutCount(matching, navigation.month),
                dots = if (isList) emptyMap() else matching.associate { it.date to dotsUi(it, options.oneDot) },
                entries = if (isList) matching.asReversed().map { entryUi(it, unit) } else emptyList(),
                hasEarlier = isList && loaded.hasEarlier,
                panel = panel?.let { panelUi(it, unit) },
                filter =
                    if (isPicker) {
                        CalendarFilterUi()
                    } else {
                        filterUi(filter, filterInput, loaded, chosenExercise, weightUnit)
                    },
                pickedDate = navigation.pickedDate,
                previousWorkout = if (isPicker) null else step(DayDirection.BACKWARD),
                nextWorkout = if (isPicker) null else step(DayDirection.FORWARD),
            )
        }

        private fun optionsOf(preferences: Preferences) =
            preferences.options.let { if (isPicker) it.copy(view = CalendarView.MONTH) else it }

        private fun filterOf(
            input: FilterInput,
            loaded: Loaded,
            chosen: Exercise?,
            weightUnit: UnitSystem,
        ): CalendarFilter {
            if (isPicker) return CalendarFilter()
            val categoryIds = loaded.categories.mapTo(mutableSetOf()) { it.id }
            return CalendarFilter(
                categoryIds = input.categoryIds.filterTo(mutableSetOf()) { it in categoryIds },
                categoryMatch = input.categoryMatch,
                exerciseId = chosen?.id,
                minWeightKg = input.minWeightKg(weightUnit),
                minReps = input.repsText.toIntOrNull(),
            ).forExercise(chosen)
        }

        private fun filterUi(
            filter: CalendarFilter,
            input: FilterInput,
            loaded: Loaded,
            chosen: Exercise?,
            weightUnit: UnitSystem,
        ) = CalendarFilterUi(
            isActive = filter.isActive,
            isDialogOpen = input.isDialogOpen,
            categories =
                loaded.categories.map {
                    FilterCategoryUi(it.id, it.name, it.color, isSelected = it.id in filter.categoryIds)
                },
            categoryMatch = input.categoryMatch,
            exercises = loaded.exercises.map { FilterExerciseUi(it.id, it.name) },
            selectedExercise = chosen?.let { FilterExerciseUi(it.id, it.name) },
            showWeight = chosen?.type?.hasWeight == true,
            showReps = chosen?.type?.hasReps == true,
            weightText = input.weightTextIn(weightUnit),
            repsText = input.repsText,
            weightUnit = weightUnit,
        )

        private fun dotsUi(
            day: WorkoutDay,
            oneDot: Boolean,
        ): DayDotsUi {
            val dots = WorkoutDays.dots(day, oneDot)
            return DayDotsUi(dots.categories.map { it.color }, dots.hidden, day.categories.map { it.name })
        }

        private fun entryUi(
            day: WorkoutDay,
            unit: UnitSystem,
        ) = CalendarEntryUi(
            date = day.date,
            // The list has room for every category.
            dots =
                DayDotsUi(
                    day.categories.map { it.color },
                    hidden = 0,
                    categoryNames = day.categories.map { it.name },
                ),
            exercises = exercisesUi(day, unit),
        )

        private fun panelUi(
            data: PanelData,
            unit: UnitSystem,
        ): DayPanelUi {
            val labels =
                data.supersets
                    .flatMap { superset -> superset.exerciseIds.map { it to SupersetLabel.of(superset) } }
                    .toMap()
            val exercises =
                data.day
                    ?.let { exercisesUi(it, unit) }
                    .orEmpty()
                    .map { it.copy(superset = labels[it.exerciseId]) }
            return DayPanelUi(
                date = data.date,
                exercises = exercises,
                comment = data.comment,
                categoryNames =
                    data.day
                        ?.categories
                        ?.map { it.name }
                        .orEmpty(),
                duration = data.duration,
            )
        }

        private fun exercisesUi(
            day: WorkoutDay,
            unit: UnitSystem,
        ) = day.exercises.map { entry ->
            CalendarExerciseUi(
                exerciseId = entry.exercise.id,
                name = entry.exercise.name,
                type = entry.exercise.type,
                weightUnit = weightUnitSystem(entry.exercise, unit),
                sets = DropChains.numbered(entry.sets),
                topSet = PersonalRecords.topSet(entry.exercise.type, entry.sets),
                setCount = SetCounting.count(entry.sets),
            )
        }

        /** The visible month changed (a swipe or an arrow). */
        fun onMonthChange(month: YearMonth) {
            savedState[MONTH] = month.toString()
        }

        fun onPreviousMonth() = onMonthChange(parseMonth(savedState[MONTH] ?: "")?.minusMonths(1) ?: startMonth())

        fun onNextMonth() = onMonthChange(parseMonth(savedState[MONTH] ?: "")?.plusMonths(1) ?: startMonth())

        /** Shows the month of today, as the clock says now, and marks today. */
        fun onTodayClick() {
            val today = currentDate()
            onMonthChange(YearMonth.from(today))
            if (!isPicker) savedState[SELECTED] = today.toString()
        }

        /** The screen came (back) to the foreground: check whether the day has changed meanwhile. */
        fun onScreenStarted() = foregrounds.update { it + 1 }

        /** A day was tapped: in the picker it is the result, otherwise it is selected and its panel shows. */
        fun onDayClick(date: LocalDate) {
            if (isPicker) pickedDate.value = date else savedState[SELECTED] = date.toString()
        }

        /** The route has handed the picked date on. */
        fun onPickHandled() {
            pickedDate.value = null
        }

        /** Moves to the nearest earlier workout that passes the filter, if there is one. */
        fun onPreviousWorkoutClick() = goToWorkout(uiState.value.previousWorkout)

        /** Moves to the nearest later workout that passes the filter, if there is one. */
        fun onNextWorkoutClick() = goToWorkout(uiState.value.nextWorkout)

        // Selects the day (its panel shows), shows its month, and in the list view loads back to its year.
        private fun goToWorkout(date: LocalDate?) {
            if (date == null || isPicker) return
            savedState[SELECTED] = date.toString()
            savedState[MONTH] = YearMonth.from(date).toString()
            val yearsBack = currentDate().year - date.year + 1
            if (yearsBack > (savedState[LIST_YEARS] ?: 1)) savedState[LIST_YEARS] = yearsBack
        }

        /** The list loads one more year back. */
        fun onLoadEarlier() {
            savedState[LIST_YEARS] = (savedState[LIST_YEARS] ?: 1) + 1
        }

        fun onViewChange(view: CalendarView) = updateOptions { it.copy(view = view) }

        fun onOneDotChange(oneDot: Boolean) = updateOptions { it.copy(oneDot = oneDot) }

        fun onListShowDotsChange(show: Boolean) = updateOptions { it.copy(listShowDots = show) }

        fun onListShowCategoryNamesChange(show: Boolean) = updateOptions { it.copy(listShowCategoryNames = show) }

        fun onListShowSetsChange(show: Boolean) = updateOptions { it.copy(listShowSets = show) }

        private fun updateOptions(change: (CalendarDisplayOptions) -> CalendarDisplayOptions) {
            viewModelScope.launch {
                settings.setCalendarDisplayOptions(
                    change(settings.calendarDisplayOptions.first()),
                )
            }
        }

        /** Opens the filter dialog. */
        fun onFilterClick() {
            savedState[FILTER_DIALOG] = true
        }

        fun onFilterDismiss() {
            savedState[FILTER_DIALOG] = false
        }

        /** Removes every part of the filter. */
        fun onFilterClear() {
            savedState[FILTER_CATEGORIES] = LongArray(0)
            savedState[FILTER_MATCH] = CategoryMatch.ALL.name
            clearExercise()
        }

        fun onFilterCategoryToggle(categoryId: Long) {
            val chosen = (savedState.get<LongArray>(FILTER_CATEGORIES)?.toMutableSet() ?: mutableSetOf())
            if (!chosen.add(categoryId)) chosen.remove(categoryId)
            savedState[FILTER_CATEGORIES] = chosen.toLongArray()
        }

        fun onFilterMatchChange(match: CategoryMatch) {
            savedState[FILTER_MATCH] = match.name
        }

        /** Chooses the exercise of the filter, or none with null; the criteria typed for another exercise are dropped. */
        fun onFilterExerciseChange(exerciseId: Long?) {
            clearExercise()
            if (exerciseId != null) savedState[FILTER_EXERCISE] = exerciseId
        }

        /** The "weight at least" field now holds [text], in the unit the field shows. */
        fun onFilterWeightChange(text: String) {
            savedState[FILTER_WEIGHT] = text.filter { it.isDigit() || it == '.' || it == ',' }.take(MAX_NUMBER_LENGTH)
            savedState[FILTER_WEIGHT_UNIT] = uiState.value.filter.weightUnit.name
        }

        /** The "reps at least" field now holds [text]. */
        fun onFilterRepsChange(text: String) {
            savedState[FILTER_REPS] = text.filter { it.isDigit() }.take(MAX_REPS_LENGTH)
        }

        private fun clearExercise() {
            savedState[FILTER_EXERCISE] = NO_EXERCISE
            savedState[FILTER_WEIGHT] = ""
            savedState[FILTER_WEIGHT_UNIT] = ""
            savedState[FILTER_REPS] = ""
        }

        private data class Navigation(
            val month: YearMonth,
            val selected: LocalDate?,
            val today: LocalDate,
            val pickedDate: LocalDate?,
        )

        /**
         * Where the previous and next workout controls start from: the selected day, else today when the month view
         * shows today's month or in the list view, else just outside the shown month so the first step lands in it.
         */
        private class Anchor(
            val selected: LocalDate?,
            val today: LocalDate,
            val month: YearMonth,
            val isList: Boolean,
        ) {
            fun from(direction: DayDirection): LocalDate =
                when {
                    selected != null -> selected
                    isList || month == YearMonth.from(today) -> today
                    direction == DayDirection.BACKWARD -> month.atEndOfMonth().plusDays(1)
                    else -> month.atDay(1).minusDays(1)
                }
        }

        private data class Preferences(
            val weekStart: WeekStart,
            val options: CalendarDisplayOptions,
            val unitSystem: UnitSystem,
        )

        private data class FilterInput(
            val categoryIds: Set<Long>,
            val categoryMatch: CategoryMatch,
            val exerciseId: Long?,
            val weightText: String,
            val weightUnit: UnitSystem?,
            val repsText: String,
            val isDialogOpen: Boolean,
        ) {
            // The weight is kept as it was typed together with the unit it was typed in; when the unit shown
            // changes, the same physical weight is shown in the new unit (100 kg becomes 220.46 lb).
            fun minWeightKg(shownIn: UnitSystem): Double? =
                parseDecimal(weightText)?.let { UnitConverter.toStoredKilograms(it, weightUnit ?: shownIn) }

            fun weightTextIn(shownIn: UnitSystem): String {
                val kilograms = minWeightKg(shownIn)
                return if (weightUnit == null || weightUnit == shownIn || kilograms == null) {
                    weightText
                } else {
                    formatWeight(UnitConverter.toDisplayWeight(kilograms, shownIn))
                }
            }
        }

        private class Loaded(
            val days: List<WorkoutDay>,
            val exercises: List<Exercise>,
            val categories: List<Category>,
            val hasEarlier: Boolean,
        )

        private class PanelData(
            val date: LocalDate,
            val day: WorkoutDay?,
            val comment: String?,
            val duration: Duration?,
            val supersets: List<Superset>,
        )

        private data class Range(
            val from: LocalDate,
            val to: LocalDate,
            val isList: Boolean,
        )

        private fun visibleRange(
            month: YearMonth,
            view: CalendarView,
            years: Int,
            today: LocalDate,
        ): Range =
            when (view) {
                CalendarView.MONTH -> {
                    Range(month.minusMonths(1).atDay(1), month.plusMonths(1).atEndOfMonth(), isList = false)
                }

                // From the first day of the oldest loaded year to the end of next year, so a workout planned a
                // little ahead is listed too.
                CalendarView.LIST -> {
                    Range(
                        Year.of(today.year - (years - 1)).atDay(1),
                        Year.of(today.year + 1).atMonth(Month.DECEMBER).atEndOfMonth(),
                        isList = true,
                    )
                }
            }

        private companion object {
            const val MONTH = "month"
            const val SELECTED = "selected_date"
            const val LIST_YEARS = "list_years"
            const val FILTER_CATEGORIES = "filter_categories"
            const val FILTER_MATCH = "filter_match"
            const val FILTER_EXERCISE = "filter_exercise"
            const val FILTER_WEIGHT = "filter_weight"
            const val FILTER_WEIGHT_UNIT = "filter_weight_unit"
            const val FILTER_REPS = "filter_reps"
            const val FILTER_DIALOG = "filter_dialog"
            const val NO_EXERCISE = -1L
            val EARLIEST_DATE: LocalDate = LocalDate.of(1900, 1, 1)
            val LATEST_DATE: LocalDate = LocalDate.of(9999, 12, 31)
            const val MAX_NUMBER_LENGTH = 8
            const val MAX_REPS_LENGTH = 4
        }
    }

/**
 * The unit system the weight of [exercise] is shown in: its own unit when it has one, else the app's [appSystem]
 * ([WeightUnitRules.resolve]). This is the one place the calendar decides it.
 */
private fun weightUnitSystem(
    exercise: Exercise,
    appSystem: UnitSystem,
): UnitSystem = WeightUnitRules.resolve(exercise.weightUnit, appSystem)

/** A weight for a text field: at most two decimals, without trailing zeros. */
private fun formatWeight(value: Double): String =
    BigDecimal
        .valueOf(value)
        .setScale(2, RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString()

private fun parseDate(text: String): LocalDate? =
    try {
        LocalDate.parse(text)
    } catch (_: DateTimeException) {
        null
    }

private fun parseMonth(text: String): YearMonth? =
    try {
        YearMonth.parse(text)
    } catch (_: DateTimeException) {
        null
    }

/** A decimal number typed with "." or "," as the separator, or null if it is empty or not a number. */
private fun parseDecimal(text: String): Double? =
    text.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
