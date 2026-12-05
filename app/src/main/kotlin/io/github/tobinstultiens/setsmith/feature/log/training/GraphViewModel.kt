package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRanges
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRepCounts
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphSeries
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.navigation.ExerciseTabsKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

/**
 * Drives the Graph tab of the training screen of one exercise (PRG-03). The metric, the range (with a custom range),
 * the rep count of "Weight for reps" and the tapped point are kept in [SavedStateHandle], so they survive rotation and
 * the app being killed; the options (points, trend line, y-axis at zero) are stored settings shared by every
 * exercise. The numbers come from [GraphSeries] and the dates from [GraphRanges]; this class picks the sets and hands
 * the result to the screen. Choosing another metric never changes the exercise's stored default graph.
 */
@HiltViewModel(assistedFactory = GraphViewModel.Factory::class)
class GraphViewModel
    @AssistedInject
    constructor(
        @Assisted key: ExerciseTabsKey,
        private val savedState: SavedStateHandle,
        private val settings: SettingsRepository,
        private val exercises: ExerciseRepository,
        private val clock: Clock,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(key: ExerciseTabsKey): GraphViewModel
        }

        private val exerciseId = key.exerciseId

        // Null until the sets are read.
        private val loaded = MutableStateFlow<List<WorkoutSet>?>(null)
        private val shareRequest = MutableStateFlow<GraphShareRequest?>(null)
        private val metricCode = savedState.getStateFlow<String?>(KEY_METRIC, null)
        private val rangeName = savedState.getStateFlow<String?>(KEY_RANGE, null)
        private val start = savedState.getStateFlow<String?>(KEY_START, null)
        private val end = savedState.getStateFlow<String?>(KEY_END, null)
        private val repCount = savedState.getStateFlow<Int?>(KEY_REPS, null)
        private val selectedX = savedState.getStateFlow<Double?>(KEY_SELECTED, null)

        init {
            onShown()
        }

        val uiState: StateFlow<GraphUiState> =
            combine(
                combine(loaded, exercises.observeExercises(), ::Pair),
                combine(metricCode, rangeName, start, end, ::Choice),
                combine(repCount, selectedX, ::Pair),
                combine(settings.unitSystem, settings.graphOptions, shareRequest, ::Triple),
            ) { (sets, allExercises), choice, (reps, selected), (appSystem, options, share) ->
                val exercise = allExercises.firstOrNull { it.id == exerciseId }
                if (sets == null || exercise == null) {
                    GraphUiState(options = options)
                } else {
                    val weightSystem = WeightUnitRules.resolve(exercise.weightUnit, appSystem)
                    val shown = Shown(exercise, sets, weightSystem, appSystem, options, share)
                    stateFor(shown, choice, reps, selected)
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), GraphUiState())

        private fun stateFor(
            shown: Shown,
            choice: Choice,
            savedReps: Int?,
            savedSelectedX: Double?,
        ): GraphUiState {
            val (exercise, sets) = shown
            val metrics = GraphMetric.forType(exercise.type)
            val metric =
                GraphMetric.fromCode(choice.metric)?.takeIf { it in metrics }
                    ?: GraphMetric.keptFor(exercise.defaultGraph, exercise.type)
                    ?: metrics.firstOrNull()
            val range = GraphRange.fromName(choice.range, DEFAULT_RANGE)
            val from = parseDate(choice.start)
            val to = parseDate(choice.end)
            val span = GraphRanges.span(range, LocalDate.now(clock), DateSpan(from, to))
            val reps = (savedReps ?: GraphRepCounts.default(sets)).coerceIn(GraphRepCounts.MIN, GraphRepCounts.MAX)
            val series =
                metric?.let { GraphSeries.of(exercise.type, sets, it, span, reps, shown.weightSystem, shown.appSystem) }
            val selectedIndex =
                savedSelectedX?.let { x -> series?.points?.indexOfFirst { it.x == x }?.takeIf { it >= 0 } }
            return GraphUiState(
                isLoading = false,
                exerciseName = exercise.name,
                exerciseType = exercise.type,
                metrics = metrics,
                metric = metric,
                range = range,
                customStart = from,
                customEnd = to,
                span = span,
                repCount = reps,
                options = shown.options,
                weightSystem = shown.weightSystem,
                hasSets = sets.isNotEmpty(),
                series = series,
                selected = selectedIndex?.let { series?.points?.get(it) },
                selectedIndex = selectedIndex,
                shareRequest = shown.share,
            )
        }

        /** The tab is shown: reads the sets again, so a set logged on the Track tab is in the graph. */
        fun onShown() {
            viewModelScope.launch { loaded.value = exercises.getLoggedSets(exerciseId) }
        }

        /** A metric was chosen; the tapped point is forgotten. */
        fun onMetricChange(metric: GraphMetric) {
            savedState[KEY_METRIC] = metric.code
            savedState[KEY_SELECTED] = null
        }

        /** A range was chosen. The custom range starts as today to today when it has not been chosen yet. */
        fun onRangeChange(range: GraphRange) {
            savedState[KEY_RANGE] = range.name
            savedState[KEY_SELECTED] = null
            if (range == GraphRange.CUSTOM && parseDate(start.value) == null && parseDate(end.value) == null) {
                val today = LocalDate.now(clock).toString()
                savedState[KEY_START] = today
                savedState[KEY_END] = today
            }
        }

        /** The first date of the custom range was picked. */
        fun onStartChange(date: LocalDate) {
            savedState[KEY_START] = date.toString()
            savedState[KEY_SELECTED] = null
        }

        /** The last date of the custom range was picked. */
        fun onEndChange(date: LocalDate) {
            savedState[KEY_END] = date.toString()
            savedState[KEY_SELECTED] = null
        }

        /** The rep count of "Weight for reps" was chosen, 1 to 15. */
        fun onRepCountChange(reps: Int) {
            savedState[KEY_REPS] = reps.coerceIn(GraphRepCounts.MIN, GraphRepCounts.MAX)
            savedState[KEY_SELECTED] = null
        }

        /** An option was switched; it is stored and applies to every exercise's graph. */
        fun onOptionsChange(options: GraphOptions) {
            viewModelScope.launch { settings.setGraphOptions(options) }
        }

        /** The point at [index] of the series was tapped, or none ([index] null) when the background was. */
        fun onPointSelect(index: Int?) {
            val points = uiState.value.series?.points
            savedState[KEY_SELECTED] = index?.let { points?.getOrNull(it)?.x }
        }

        /**
         * Selects the neighbouring point, [by] places further along the series (-1 the previous, 1 the next). Does
         * nothing without a selected point or past either end. For Rep Maxes the points are the rep counts, so it steps
         * across them.
         */
        fun onPointStep(by: Int) {
            val state = uiState.value
            val last = state.series?.points?.lastIndex ?: return
            val target = (state.selectedIndex ?: return) + by
            if (target in 0..last) onPointSelect(target)
        }

        /** "Share graph" was tapped: the graph as shown is held in the state until the Route has handed it over. */
        fun onShareClick() {
            val state = uiState.value
            val metric = state.metric
            val series = state.series
            val points = series?.points.orEmpty()
            if (metric != null && series != null && points.isNotEmpty()) {
                val from = state.span.start ?: points.minOf { it.date }
                val to = state.span.end ?: points.maxOf { it.date }
                shareRequest.value =
                    GraphShareRequest(state.exerciseName, metric, state.repCount, series, state.options, from, to)
            }
        }

        /** The Route has handed the request to the share sheet. */
        fun onShareRequestShown() {
            shareRequest.value = null
        }

        private data class Shown(
            val exercise: Exercise,
            val sets: List<WorkoutSet>,
            val weightSystem: UnitSystem,
            val appSystem: UnitSystem,
            val options: GraphOptions,
            val share: GraphShareRequest?,
        )

        private data class Choice(
            val metric: String?,
            val range: String?,
            val start: String?,
            val end: String?,
        )

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
            const val KEY_METRIC = "graphMetric"
            const val KEY_RANGE = "graphRange"
            const val KEY_START = "graphStart"
            const val KEY_END = "graphEnd"
            const val KEY_REPS = "graphReps"
            const val KEY_SELECTED = "graphSelected"
            val DEFAULT_RANGE = GraphRange.ALL

            /** A date from the saved state; null when it is missing or cannot be read. */
            fun parseDate(text: String?): LocalDate? = text?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        }
    }
