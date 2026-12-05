package io.github.tobinstultiens.setsmith.feature.log.training

import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphPoint
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRepCounts
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphSeries
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.time.LocalDate

/**
 * The graph to hand to the share sheet as a picture: what is shown at the moment of the tap, so a later change of the
 * tab does not alter it. The Route renders it and calls `onShareRequestShown`.
 */
data class GraphShareRequest(
    val exerciseName: String,
    val metric: GraphMetric,
    val repCount: Int,
    val series: GraphSeries,
    val options: GraphOptions,
    val from: LocalDate,
    val to: LocalDate,
)

/**
 * What the Graph tab shows (PRG-03). [metrics] are the ones that apply to the exercise's type; none gives the "no
 * graph for this type" state. [series] is null until the sets are read. [selected] is the tapped point, which stays
 * until another point or the background is tapped; [selectedIndex] is its place in [GraphSeries.points].
 *
 * @property span the dates [range] covers; for a custom range the dates [customStart] and [customEnd] give.
 * @property weightSystem the unit weights are shown in (the exercise's own unit, else the app's); the set behind a
 *   selected point is written in it.
 * @property hasSets whether the exercise has any logged set at all (the "nothing logged" state otherwise).
 */
data class GraphUiState(
    val isLoading: Boolean = true,
    val exerciseName: String = "",
    val exerciseType: ExerciseType = ExerciseType.WEIGHT_AND_REPS,
    val metrics: List<GraphMetric> = emptyList(),
    val metric: GraphMetric? = null,
    val range: GraphRange = GraphRange.ALL,
    val customStart: LocalDate? = null,
    val customEnd: LocalDate? = null,
    val span: DateSpan = DateSpan.Unbounded,
    val repCount: Int = GraphRepCounts.FALLBACK,
    val options: GraphOptions = GraphOptions.Default,
    val weightSystem: UnitSystem = UnitSystem.METRIC,
    val hasSets: Boolean = false,
    val series: GraphSeries? = null,
    val selected: GraphPoint? = null,
    val selectedIndex: Int? = null,
    val shareRequest: GraphShareRequest? = null,
) {
    /** True when the custom range holds no date because its start is after its end. */
    val isRangeInverted: Boolean get() = span.isInverted
}
