package io.github.tobinstultiens.setsmith.feature.body

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEntries
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphPoint
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRanges
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementConversion
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementGoalRules
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementSeries
import io.github.tobinstultiens.setsmith.core.domain.calc.TrendLine
import io.github.tobinstultiens.setsmith.core.domain.model.Measurement
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoalKind
import io.github.tobinstultiens.setsmith.core.domain.repository.MeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** A measurement the Graph tab's dropdown offers. */
data class GraphMeasurementOption(
    val id: Long,
    val name: String,
)

/**
 * What the Graph tab shows (BDY-02, UI-10): the measurement chosen in the dropdown ([measurementId], one of
 * [measurements]). [points] are one per day in the range ([MeasurementSeries]), in the shown [unit]; [selectedIndex] is
 * the tapped point, which stays until another point or the background is tapped. [goal] is the measurement's goal and
 * [status] where its latest entry stands against it (over all entries, not only the range); [latestValue] is that
 * entry in the shown unit, which the goal dialog offers as a start.
 *
 * @property span the dates [range] covers; for a custom range the dates [customStart] and [customEnd] give.
 * @property hasEntries whether the measurement has any entry at all (the "nothing to draw" state otherwise).
 */
data class MeasurementGraphUiState(
    val isLoading: Boolean = true,
    val measurements: List<GraphMeasurementOption> = emptyList(),
    val measurementId: Long? = null,
    val name: String = "",
    val unit: ShownUnit? = null,
    val range: GraphRange = GraphRange.ALL,
    val customStart: LocalDate? = null,
    val customEnd: LocalDate? = null,
    val span: DateSpan = DateSpan.Unbounded,
    val options: GraphOptions = GraphOptions.Default,
    val hasEntries: Boolean = false,
    val points: List<GraphPoint> = emptyList(),
    val goal: GoalSummary = GoalSummary(),
    val status: GoalStatus = GoalStatus(),
    val latestValue: Double? = null,
    val selectedIndex: Int? = null,
) {
    val selected: GraphPoint? get() = selectedIndex?.let(points::getOrNull)

    /** The least-squares line through [points], or null (see [TrendLine.of]). */
    val trend: TrendLine? get() = TrendLine.of(points)

    /** The y of the goal line: the value of a specific-value goal, in the shown unit; null for any other goal. */
    val goalLine: Double? get() = goal.value?.takeIf { goal.kind == MeasurementGoalKind.SPECIFIC_VALUE }

    /** True when the custom range holds no date because its start is after its end. */
    val isRangeInverted: Boolean get() = span.isInverted
}

/**
 * Drives the Graph tab (BDY-02). The measurement, the range (with a custom range) and the tapped point are kept in
 * [SavedStateHandle], so they survive rotation and the app being killed; the options (points, trend line, y-axis at
 * zero) are the stored settings of the exercise graphs ([GraphOptions]), so a change here changes them there. The
 * dropdown offers the measurements that are shown in the body tracker, and the chosen one when it is hidden; with none
 * chosen (or a chosen one that is gone) the first is drawn. The points come from [MeasurementSeries], the dates from
 * [GraphRanges] and the goal's status from `MeasurementGoalProgress`.
 */
@HiltViewModel
class MeasurementGraphViewModel
    @Inject
    constructor(
        private val repository: MeasurementRepository,
        private val settings: SettingsRepository,
        private val savedState: SavedStateHandle,
        private val clock: Clock,
    ) : ViewModel() {
        private val chosenId = savedState.getStateFlow<Long?>(KEY_MEASUREMENT, null)
        private val rangeName = savedState.getStateFlow<String?>(KEY_RANGE, null)
        private val start = savedState.getStateFlow<String?>(KEY_START, null)
        private val end = savedState.getStateFlow<String?>(KEY_END, null)
        private val selectedX = savedState.getStateFlow<Double?>(KEY_SELECTED, null)

        private data class Data(
            val measurement: Measurement?,
            val choices: List<GraphMeasurementOption>,
            val entries: List<MeasurementEntry>,
            val system: UnitSystem,
            val options: GraphOptions,
        )

        private data class Choice(
            val range: String?,
            val start: String?,
            val end: String?,
            val selectedX: Double?,
        )

        @OptIn(ExperimentalCoroutinesApi::class)
        val uiState: StateFlow<MeasurementGraphUiState> =
            combine(repository.observeMeasurements(), chosenId, ::Pair)
                .flatMapLatest { (all, chosen) ->
                    val measurement = all.firstOrNull { it.id == chosen } ?: all.firstOrNull { it.isEnabled }
                    val choices =
                        all
                            .filter { it.isEnabled || it.id == measurement?.id }
                            .map { GraphMeasurementOption(it.id, it.name) }
                    combine(
                        combine(
                            repository.observeEntries(measurement?.id ?: NO_MEASUREMENT),
                            settings.unitSystem,
                            settings.graphOptions,
                        ) { entries, system, options -> Data(measurement, choices, entries, system, options) },
                        combine(rangeName, start, end, selectedX, ::Choice),
                        ::stateFor,
                    )
                }.stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    MeasurementGraphUiState(),
                )

        private fun stateFor(
            data: Data,
            choice: Choice,
        ): MeasurementGraphUiState {
            val measurement = data.measurement
            val range = GraphRange.fromName(choice.range, DEFAULT_RANGE)
            val from = parseDate(choice.start)
            val to = parseDate(choice.end)
            val span = GraphRanges.span(range, LocalDate.now(clock), DateSpan(from, to))
            if (measurement == null) {
                return MeasurementGraphUiState(isLoading = false, options = data.options, range = range, span = span)
            }
            val points = MeasurementSeries.of(data.entries, span, measurement.unit, data.system)
            val selectedIndex = choice.selectedX?.let { x -> points.indexOfFirst { it.x == x }.takeIf { it >= 0 } }
            val goalEntries = GoalEntries.of(data.entries)
            return MeasurementGraphUiState(
                isLoading = false,
                measurements = data.choices,
                measurementId = measurement.id,
                name = measurement.name,
                unit = measurement.shownUnit(data.system),
                range = range,
                customStart = from,
                customEnd = to,
                span = span,
                options = data.options,
                hasEntries = data.entries.isNotEmpty(),
                points = points,
                goal = measurement.goalSummary(data.system),
                status = measurement.goalStatus(goalEntries, data.system),
                latestValue =
                    goalEntries.latest?.let { MeasurementConversion.toShown(it.value, measurement.unit, data.system) },
                selectedIndex = selectedIndex,
            )
        }

        /** Another measurement was chosen in the dropdown; the tapped point does not carry over. */
        fun onMeasurementChange(id: Long) {
            savedState[KEY_MEASUREMENT] = id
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

        /** An option was switched; it is stored and applies to every graph, the exercise graphs too. */
        fun onOptionsChange(options: GraphOptions) {
            viewModelScope.launch { settings.setGraphOptions(options) }
        }

        /** The point at [index] was tapped, or none ([index] null) when the background was. */
        fun onPointSelect(index: Int?) {
            savedState[KEY_SELECTED] =
                index?.let {
                    uiState.value.points
                        .getOrNull(it)
                        ?.x
                }
        }

        /**
         * Selects the neighbouring point, [by] places further along (-1 the previous, 1 the next). Does nothing
         * without a selected point or past either end.
         */
        fun onPointStep(by: Int) {
            val state = uiState.value
            val target = (state.selectedIndex ?: return) + by
            if (target in state.points.indices) onPointSelect(target)
        }

        /**
         * Stores the goal chosen in the goal dialog (BDY-02) for the drawn measurement: [kind] and, for a specific value,
         * [shownValue] in the shown unit. The domain rule converts and checks it ([MeasurementGoalRules.goalFrom]): a
         * value it refuses stores nothing. A specific value is always written, also unchanged, so it starts again from
         * the latest entry (the repository records that start value); an unchanged direction or "no goal" is not
         * written again.
         */
        fun setGoal(
            kind: MeasurementGoalKind,
            shownValue: Double,
        ) {
            val id = uiState.value.measurementId ?: return
            viewModelScope.launch {
                val measurement = repository.observeMeasurements().first().firstOrNull { it.id == id }
                val system = settings.unitSystem.first()
                val goal =
                    measurement?.let { MeasurementGoalRules.goalFrom(kind, shownValue, it.unit, system, it.goal) }
                val changed = goal is MeasurementGoal.SpecificValue || goal != measurement?.goal
                if (measurement != null && goal != null && changed) repository.setGoal(id, goal)
            }
        }

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
            const val NO_MEASUREMENT = 0L
            const val KEY_MEASUREMENT = "bodyGraphMeasurement"
            const val KEY_RANGE = "bodyGraphRange"
            const val KEY_START = "bodyGraphStart"
            const val KEY_END = "bodyGraphEnd"
            const val KEY_SELECTED = "bodyGraphSelected"
            val DEFAULT_RANGE = GraphRange.ALL

            /** A date from the saved state; null when it is missing or cannot be read. */
            fun parseDate(text: String?): LocalDate? = text?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        }
    }
