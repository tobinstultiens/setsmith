package io.github.tobinstultiens.setsmith.feature.progress.analysis

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.AnalysisPeriods
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRangeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetWorkoutDurationsUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/**
 * Drives the analysis screen (PRG-06) with its three views: the breakdown, the yearly comparison and the workout
 * duration. Every choice (the view, the period with the drill-down path, the open category, the metrics, the years
 * and filters, the duration range) is kept in [SavedStateHandle], so it survives rotation and the app being killed;
 * none is a setting. The numbers come from [WorkoutBreakdowns][io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutBreakdowns]
 * and the other calculations in `:core:domain`; this class reads the sets of the dates a view needs and hands the
 * results to the screen.
 */
@HiltViewModel
class AnalysisViewModel
    @Inject
    constructor(
        private val savedState: SavedStateHandle,
        settings: SettingsRepository,
        categories: CategoryRepository,
        exercises: ExerciseRepository,
        private val workouts: WorkoutRepository,
        private val ranges: WorkoutRangeRepository,
        private val durations: GetWorkoutDurationsUseCase,
        private val clock: Clock,
    ) : ViewModel() {
        private val today: LocalDate get() = LocalDate.now(clock)
        private val view = MutableStateFlow(savedState.view())
        private val breakdown = MutableStateFlow(savedState.restoreBreakdown(today))
        private val yearly = MutableStateFlow(savedState.restoreYearly())
        private val duration = MutableStateFlow(savedState.restoreDuration())

        private val basics: Flow<Basics> =
            combine(
                settings.unitSystem,
                settings.weekStart,
                categories.observeCategories(),
                exercises.observeExercises(),
            ) { system, weekStart, allCategories, allExercises ->
                Basics(system, weekStart, allCategories, allExercises, today)
            }

        @OptIn(ExperimentalCoroutinesApi::class)
        val uiState: StateFlow<AnalysisUiState> =
            combine(view, basics) { chosen, shared -> chosen to shared }
                .flatMapLatest { (chosen, shared) ->
                    when (chosen) {
                        AnalysisView.BREAKDOWN -> breakdownFlow(shared)
                        AnalysisView.YEARLY -> yearlyFlow(shared)
                        AnalysisView.DURATION -> durationFlow(shared)
                    }.map { state -> state.copy(isLoading = false, view = chosen, weightSystem = shared.system) }
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), AnalysisUiState())

        @OptIn(ExperimentalCoroutinesApi::class)
        private fun breakdownFlow(shared: Basics): Flow<AnalysisUiState> =
            breakdown.flatMapLatest { choice ->
                val (from, to) = choice.readSpan(shared)
                ranges.observeSetsBetween(from, to).map { sets ->
                    AnalysisUiState(breakdown = breakdownState(choice, shared, sets))
                }
            }

        @OptIn(ExperimentalCoroutinesApi::class)
        private fun yearlyFlow(shared: Basics): Flow<AnalysisUiState> =
            yearly.flatMapLatest { choice ->
                val (from, to) = choice.readSpan(shared.today)
                ranges.observeSetsBetween(from, to).map { sets ->
                    AnalysisUiState(yearly = yearlyState(choice, shared, workouts.getWorkoutDates(), sets))
                }
            }

        @OptIn(ExperimentalCoroutinesApi::class)
        private fun durationFlow(shared: Basics): Flow<AnalysisUiState> =
            duration.flatMapLatest { choice ->
                flow {
                    val (from, to) = AnalysisPeriods.closed(choice.span(shared.today))
                    val found = durations(from, to)
                    emit(AnalysisUiState(duration = durationState(choice, shared.today, found)))
                }
            }

        private fun update(transform: (BreakdownChoice) -> BreakdownChoice) {
            val next = transform(breakdown.value)
            breakdown.value = next
            savedState.save(next)
        }

        private fun updateYearly(transform: (YearlyChoice) -> YearlyChoice) {
            val next = transform(yearly.value)
            yearly.value = next
            savedState.save(next)
        }

        private fun updateDuration(transform: (DurationChoice) -> DurationChoice) {
            val next = transform(duration.value)
            duration.value = next
            savedState.save(next)
        }

        /** Another view was chosen. */
        fun onViewChange(chosen: AnalysisView) {
            view.value = chosen
            savedState[AnalysisKeys.VIEW] = chosen.name
        }

        /** A period kind was chosen: the drill-down path and the open category are left. */
        fun onPeriodChange(kind: StatisticsPeriodKind) =
            update { choice ->
                val shown = uiState.value.breakdown.span
                val custom =
                    if (kind == StatisticsPeriodKind.CUSTOM && choice.custom == DateSpan.Unbounded) {
                        DateSpan(shown.start ?: today, shown.end ?: today)
                    } else {
                        choice.custom
                    }
                choice.copy(kind = kind, custom = custom, drill = emptyList(), categoryId = null)
            }

        /** The arrow to the previous ([delta] -1) or next (1) period was tapped. */
        fun onStep(delta: Int) = update { it.copy(anchor = AnalysisPeriods.step(it.kind, it.anchor, delta)) }

        /** The first date of the custom range was picked. */
        fun onStartChange(date: LocalDate) = update { it.copy(custom = it.custom.copy(start = date)) }

        /** The last date of the custom range was picked. */
        fun onEndChange(date: LocalDate) = update { it.copy(custom = it.custom.copy(end = date)) }

        /** A figure to order and measure the rows by was chosen. */
        fun onMetricChange(metric: BreakdownMetric) = update { it.copy(metric = metric) }

        /** A category was tapped: its exercises are listed. */
        fun onCategoryOpen(categoryId: Long) = update { it.copy(categoryId = categoryId) }

        /** A month of the year or a week of the month listed below was tapped: it opens, and Back returns here. */
        fun onChildOpen(child: ChildPeriodUi) =
            update {
                it.copy(
                    kind = child.kind,
                    anchor = child.anchor,
                    drill = it.drill + PeriodLevel(it.kind, it.anchor),
                    categoryId = null,
                )
            }

        /** Back inside the screen: out of a category, otherwise up one level of the drill-down. */
        fun onUp() =
            update { choice ->
                val parent = choice.drill.lastOrNull()
                when {
                    choice.categoryId != null -> {
                        choice.copy(categoryId = null)
                    }

                    parent != null -> {
                        choice.copy(
                            kind = parent.kind,
                            anchor = parent.anchor,
                            drill = choice.drill.dropLast(1),
                        )
                    }

                    else -> {
                        choice
                    }
                }
            }

        /** A figure of the yearly comparison was chosen. */
        fun onYearlyMetricChange(metric: BreakdownMetric) = updateYearly { it.copy(metric = metric) }

        /** A year was ticked or unticked (at least one and at most four stay). */
        fun onYearToggle(year: Int) =
            updateYearly {
                val chosen = it.years ?: AnalysisPeriods.defaultYears(today)
                it.copy(years = AnalysisPeriods.toggleYear(chosen, year))
            }

        /** The yearly comparison was limited to a category, or to all ([categoryId] null); the exercise is cleared. */
        fun onYearlyCategoryChange(categoryId: Long?) =
            updateYearly { it.copy(categoryId = categoryId, exerciseId = null) }

        /** The yearly comparison was limited to an exercise of the chosen category, or to the whole category. */
        fun onYearlyExerciseChange(exerciseId: Long?) = updateYearly { it.copy(exerciseId = exerciseId) }

        /** A duration range was chosen. The custom range starts as today to today when it has not been chosen yet. */
        fun onRangeChange(range: GraphRange) =
            updateDuration {
                val custom =
                    if (range == GraphRange.CUSTOM &&
                        it.custom == DateSpan.Unbounded
                    ) {
                        DateSpan(today, today)
                    } else {
                        it.custom
                    }
                it.copy(range = range, custom = custom, selectedX = null)
            }

        /** The first date of the duration graph's custom range was picked. */
        fun onDurationStartChange(date: LocalDate) =
            updateDuration { it.copy(custom = it.custom.copy(start = date), selectedX = null) }

        /** The last date of the duration graph's custom range was picked. */
        fun onDurationEndChange(date: LocalDate) =
            updateDuration { it.copy(custom = it.custom.copy(end = date), selectedX = null) }

        /** The point at [index] of the duration graph was tapped, or none ([index] null) when the background was. */
        fun onPointSelect(index: Int?) =
            updateDuration { choice ->
                val points =
                    uiState.value.duration.series
                        ?.points
                choice.copy(
                    selectedX =
                        index?.let {
                            points
                                ?.getOrNull(it)
                                ?.date
                                ?.toEpochDay()
                                ?.toDouble()
                        },
                )
            }

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
        }
    }
