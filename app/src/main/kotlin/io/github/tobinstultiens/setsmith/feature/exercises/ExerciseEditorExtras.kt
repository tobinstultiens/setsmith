package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.IncrementError
import io.github.tobinstultiens.setsmith.core.domain.calc.LinkError
import io.github.tobinstultiens.setsmith.core.domain.calc.RestTime
import io.github.tobinstultiens.setsmith.core.domain.calc.RestTimeError
import io.github.tobinstultiens.setsmith.core.ui.component.NumberStepperLogic
import io.github.tobinstultiens.setsmith.core.ui.component.TimeEntry
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import kotlinx.coroutines.flow.drop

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

/**
 * The exercise's own weight increment, in the unit its weights are shown in ([ExerciseEditorUiState.incrementUnit]);
 * empty means the app's increment, which the hint names. Only what the user types is reported: showing the stored
 * increment is not an edit.
 */
@Composable
internal fun IncrementField(
    state: ExerciseEditorUiState,
    onIncrementChange: (Double?) -> Unit,
) {
    val locale = currentLocale()
    val text = rememberTextFieldState(state.weightIncrement?.let { NumberStepperLogic.format(it, locale) }.orEmpty())
    val currentOnChange by rememberUpdatedState(onIncrementChange)
    LaunchedEffect(text, locale) {
        snapshotFlow { text.text.toString() }
            .drop(1)
            .collect { currentOnChange(NumberStepperLogic.parse(it, locale)) }
    }
    val sanitizer =
        InputTransformation {
            val clean = NumberStepperLogic.sanitize(asCharSequence().toString(), locale)
            if (clean != asCharSequence().toString()) replace(0, length, clean)
        }
    val unit = stringResource(state.incrementUnit.weightLabel())
    TextField(
        state = text,
        label = { Text(stringResource(R.string.exercise_increment, unit)) },
        isError = state.incrementError != null,
        supportingText = {
            Text(
                when (state.incrementError) {
                    IncrementError.NOT_ABOVE_ZERO -> {
                        stringResource(R.string.exercise_increment_not_above_zero)
                    }

                    null -> {
                        val app = NumberStepperLogic.format(state.appIncrement, locale) + " " + unit
                        stringResource(R.string.exercise_increment_default, app)
                    }
                },
            )
        },
        inputTransformation = sanitizer,
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The default rest time in minutes and seconds (the shared time entry); 0:00 means the app's default. */
@Composable
internal fun RestField(
    seconds: Long,
    error: RestTimeError?,
    onRestChange: (Long) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
        Text(
            stringResource(R.string.exercise_rest),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        TimeEntry(seconds = seconds, onSecondsChange = onRestChange, showHours = false)
        Text(
            text =
                when (error) {
                    RestTimeError.TOO_LONG -> {
                        stringResource(
                            R.string.exercise_rest_too_long,
                            (RestTime.MAX_SECONDS / SECONDS_PER_MINUTE).toInt(),
                        )
                    }

                    null -> {
                        stringResource(R.string.exercise_rest_default)
                    }
                },
            style = MaterialTheme.typography.bodySmall,
            color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private const val SECONDS_PER_MINUTE = 60

/** The default graph, out of the metrics of the form's type; a type without any shows no field. */
@Composable
internal fun DefaultGraphChoice(
    state: ExerciseEditorUiState,
    onSelect: (GraphMetric?) -> Unit,
) {
    if (state.graphOptions.isEmpty()) return
    val none = stringResource(R.string.exercise_default_graph_none)
    Choice(
        label = stringResource(R.string.exercise_default_graph),
        selected = state.defaultGraph?.let { stringResource(it.label()) } ?: none,
        options =
            listOf<Pair<GraphMetric?, String>>(null to none) +
                state.graphOptions.map { it to stringResource(it.label()) },
        onSelect = onSelect,
    )
}

/** The favourite star as a switch: a favourite is listed under Favourites at the top of the exercise picker. */
@Composable
internal fun FavouriteSwitch(
    isFavourite: Boolean,
    onFavouriteChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.MinTouchTarget)
                .toggleable(value = isFavourite, role = Role.Switch, onValueChange = onFavouriteChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.exercise_favourite), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.exercise_favourite_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = isFavourite, onCheckedChange = null)
    }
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
