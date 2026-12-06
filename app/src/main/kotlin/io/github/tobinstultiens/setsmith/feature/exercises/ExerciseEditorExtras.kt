package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.LinkError

/** The link of an exercise (EXR-03): an http or https address, refused at the field otherwise; empty for none. */
@Composable
internal fun LinkField(
    initial: String,
    error: LinkError?,
    onLinkChange: (String) -> Unit,
) {
    val text = rememberTextFieldState(initial)
    val currentOnChange by rememberUpdatedState(onLinkChange)
    LaunchedEffect(text) {
        snapshotFlow { text.text.toString() }.collect { currentOnChange(it) }
    }
    TextField(
        state = text,
        label = { Text(stringResource(R.string.exercise_link)) },
        isError = error != null,
        supportingText = { Text(stringResource(error?.message() ?: R.string.exercise_link_hint)) },
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth(),
    )
}

@StringRes
internal fun LinkError.message(): Int =
    when (this) {
        LinkError.NOT_WEB -> R.string.exercise_link_not_web
        LinkError.MALFORMED -> R.string.exercise_link_malformed
    }

@StringRes
internal fun GraphMetric.label(): Int =
    when (this) {
        GraphMetric.ESTIMATED_ONE_REP_MAX -> R.string.graph_metric_estimated_1rm
        GraphMetric.MAX_WEIGHT -> R.string.graph_metric_max_weight
        GraphMetric.WORKOUT_VOLUME -> R.string.graph_metric_workout_volume
        GraphMetric.WORKOUT_REPS -> R.string.graph_metric_workout_reps
        GraphMetric.MAX_REPS -> R.string.graph_metric_max_reps
        GraphMetric.WEIGHT_FOR_REPS -> R.string.graph_metric_weight_for_reps
        GraphMetric.REP_MAXES -> R.string.graph_metric_rep_maxes
        GraphMetric.MAX_DISTANCE -> R.string.graph_metric_max_distance
        GraphMetric.MAX_TIME -> R.string.graph_metric_max_time
        GraphMetric.MAX_SPEED -> R.string.graph_metric_max_speed
        GraphMetric.MAX_PACE -> R.string.graph_metric_max_pace
        GraphMetric.TOTAL_DISTANCE -> R.string.graph_metric_total_distance
        GraphMetric.TOTAL_TIME -> R.string.graph_metric_total_time
    }
