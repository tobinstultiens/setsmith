package io.github.tobinstultiens.setsmith.feature.progress.statistics

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseStatistics
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticBest
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriods
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.navigation.StatisticsKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

/**
 * Drives the statistics screen of one exercise (PRG-04): the totals and bests of its logged sets over a period.
 * The period, the custom range and the open "set behind it" panel are kept in [SavedStateHandle], so they survive
 * rotation and the app being killed. The numbers come from [ExerciseStatistics] and the dates from
 * [StatisticsPeriods]; this class picks the sets and hands the results to the screen.
 */
@HiltViewModel(assistedFactory = StatisticsViewModel.Factory::class)
class StatisticsViewModel
    @AssistedInject
    constructor(
        @Assisted key: StatisticsKey,
        private val savedState: SavedStateHandle,
        settings: SettingsRepository,
        private val exercises: ExerciseRepository,
        private val clock: Clock,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(key: StatisticsKey): StatisticsViewModel
        }

        private val exerciseId = key.exerciseId
        private val workoutDay: LocalDate? = parseDate(key.date)
        private val day: LocalDate = workoutDay ?: LocalDate.now(clock)

        // Without a workout day there is no "this workout" period.
        private val periods =
            StatisticsPeriodKind.entries.filter { it != StatisticsPeriodKind.WORKOUT || workoutDay != null }

        // Null until the sets are read.
        private val loaded = MutableStateFlow<List<WorkoutSet>?>(null)
        private val period = savedState.getStateFlow<String?>(KEY_PERIOD, null)
        private val start = savedState.getStateFlow<String?>(KEY_START, null)
        private val end = savedState.getStateFlow<String?>(KEY_END, null)
        private val panel = savedState.getStateFlow<String?>(KEY_PANEL, null)

        init {
            viewModelScope.launch { loaded.value = exercises.getLoggedSets(exerciseId) }
        }

        val uiState: StateFlow<StatisticsUiState> =
            combine(
                combine(loaded, exercises.observeExercises(), ::Pair),
                combine(period, start, end, panel) { p, s, e, panelKind -> Choice(p, s, e, panelKind) },
                combine(settings.unitSystem, settings.weekStart, ::Pair),
            ) { (sets, allExercises), choice, (appSystem, weekStart) ->
                val exercise = allExercises.firstOrNull { it.id == exerciseId }
                val kind = periods.firstOrNull { it.name == choice.period } ?: DEFAULT_PERIOD
                val from = parseDate(choice.start)
                val to = parseDate(choice.end)
                val span = StatisticsPeriods.span(kind, day, weekStart, DateSpan(from, to))
                val type = exercise?.type
                val statistics =
                    if (sets == null || type == null) {
                        null
                    } else {
                        ExerciseStatistics.of(type, sets, span, appSystem)
                    }
                StatisticsUiState(
                    isLoading = sets == null || exercise == null,
                    exerciseName = exercise?.name.orEmpty(),
                    exerciseType = type ?: ExerciseType.WEIGHT_AND_REPS,
                    weightSystem =
                        WeightUnitRules.resolve(exercise?.weightUnit ?: ExerciseWeightUnit.APP_DEFAULT, appSystem),
                    periods = periods,
                    period = kind,
                    span = span,
                    start = from,
                    end = to,
                    statistics = statistics,
                    panel = statistics.panelFor(choice.panel),
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), StatisticsUiState())

        /** A period was chosen. The custom range starts as today to today when it has not been chosen yet. */
        fun onPeriodChange(kind: StatisticsPeriodKind) {
            savedState[KEY_PERIOD] = kind.name
            savedState[KEY_PANEL] = null
            if (kind == StatisticsPeriodKind.CUSTOM && parseDate(start.value) == null && parseDate(end.value) == null) {
                val today = LocalDate.now(clock).toString()
                savedState[KEY_START] = today
                savedState[KEY_END] = today
            }
        }

        /** The first date of the custom range was picked. */
        fun onStartChange(date: LocalDate) {
            savedState[KEY_START] = date.toString()
            savedState[KEY_PANEL] = null
        }

        /** The last date of the custom range was picked. */
        fun onEndChange(date: LocalDate) {
            savedState[KEY_END] = date.toString()
            savedState[KEY_PANEL] = null
        }

        /** A "max" or "best" value was tapped: its set is shown, or hidden when it already was. */
        fun onStatisticClick(kind: StatisticKind) {
            savedState[KEY_PANEL] = if (panel.value == kind.name) null else kind.name
        }

        /** The set behind a value was closed. */
        fun onPanelDismiss() {
            savedState[KEY_PANEL] = null
        }

        private data class Choice(
            val period: String?,
            val start: String?,
            val end: String?,
            val panel: String?,
        )

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
            const val KEY_PERIOD = "statisticsPeriod"
            const val KEY_START = "statisticsStart"
            const val KEY_END = "statisticsEnd"
            const val KEY_PANEL = "statisticsPanel"
            val DEFAULT_PERIOD = StatisticsPeriodKind.ALL_TIME

            /** A date from the key or the saved state; null when it is missing or cannot be read. */
            fun parseDate(text: String?): LocalDate? = text?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        }
    }

/** The statistic of [kind], or null when the exercise has none of it in the period. */
internal fun ExerciseStatistics.best(kind: StatisticKind): StatisticBest? =
    when (kind) {
        StatisticKind.MAX_WEIGHT -> maxWeight
        StatisticKind.MAX_REPS -> maxReps
        StatisticKind.MAX_SET_VOLUME -> maxSetVolume
        StatisticKind.BEST_ONE_REP_MAX -> bestOneRepMax
        StatisticKind.MAX_DISTANCE -> maxDistance
        StatisticKind.MAX_TIME -> maxTime
        StatisticKind.MAX_SPEED -> maxSpeed
        StatisticKind.BEST_PACE -> bestPace
    }

private fun ExerciseStatistics?.panelFor(kindName: String?): StatisticPanel? {
    val kind = StatisticKind.entries.firstOrNull { it.name == kindName } ?: return null
    return this?.best(kind)?.let { StatisticPanel(kind, it) }
}
