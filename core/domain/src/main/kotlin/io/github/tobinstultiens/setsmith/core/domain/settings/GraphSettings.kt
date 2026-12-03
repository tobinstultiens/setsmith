package io.github.tobinstultiens.setsmith.core.domain.settings

import kotlinx.coroutines.flow.Flow

/**
 * The options of the Graph tab (PRG-03), applied to every exercise's graph.
 *
 * @property showPoints a marker on every point; a single point is drawn anyway.
 * @property showTrendLine the least-squares line through the points.
 * @property startAtZero the y-axis starts at zero instead of at the lowest value.
 */
data class GraphOptions(
    val showPoints: Boolean = true,
    val showTrendLine: Boolean = false,
    val startAtZero: Boolean = false,
) {
    companion object {
        val Default = GraphOptions()
    }
}

/** The remembered options of the Graph tab, split off from [SettingsRepository] (which extends it) for the detekt limit. */
interface GraphSettings {
    /** The options last chosen; [GraphOptions.Default] until they are stored. */
    val graphOptions: Flow<GraphOptions>

    suspend fun setGraphOptions(options: GraphOptions)
}
