package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.component.SetRow
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.ProgressCount
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.SupersetHeader
import io.github.tobinstultiens.setsmith.shared.UnitLabels
import io.github.tobinstultiens.setsmith.shared.supersetBar
import io.github.tobinstultiens.setsmith.shared.supersetBarTag
import io.github.tobinstultiens.setsmith.shared.supersetMembership
import java.util.Locale

/**
 * The day's exercises with their sets on the home screen, in the day's order. A tap opens an exercise, or in
 * selection mode (LOG-07) selects or deselects it; a long press selects it. The exercises of a superset (LOG-11) have a
 * bar in its colour beside them and its name above the first one; a tap on the name opens [onSupersetClick].
 */
@Composable
internal fun WorkoutList(
    state: HomeUiState,
    locale: Locale,
    onExerciseClick: (Long) -> Unit,
    selection: HomeSelectionActions,
    onSupersetClick: (supersetId: Long) -> Unit = {},
) {
    val labels =
        UnitLabels(
            kilograms = stringResource(R.string.unit_kilograms),
            pounds = stringResource(R.string.unit_pounds),
            metres = stringResource(R.string.unit_metres),
            kilometres = stringResource(R.string.unit_kilometres),
            miles = stringResource(R.string.unit_miles),
            feet = stringResource(R.string.unit_feet),
            reps = stringResource(R.string.unit_reps),
        )
    // Each exercise shows its weights in its own resolved unit.
    val formatters =
        remember(locale, labels) { UnitSystem.entries.associateWith { SetFormatter(it, locale, labels) } }
    val selectLabel = stringResource(R.string.home_select_exercise)
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        for (exercise in state.exercises) {
            val id = exercise.exerciseId
            // In selection mode a tap selects or deselects the exercise; otherwise it opens it.
            val onClick = { if (state.isSelecting) selection.onToggle(id) else onExerciseClick(id) }
            val onLongClick = { selection.onLongClick(id) }
            val superset = exercise.superset
            if (superset != null && superset.exerciseIds.firstOrNull() == id) {
                item(key = "superset-${superset.id}") {
                    SupersetHeader(superset, onClick = { onSupersetClick(superset.id) })
                }
            }
            item(key = "exercise-$id") {
                ExerciseHeader(
                    exercise,
                    showProgress = state.showProgress,
                    onClick = onClick,
                    onLongClick = onLongClick,
                    longClickLabel = selectLabel,
                )
            }
            items(exercise.sets, key = { "set-$id-${it.set.id}" }) { numbered ->
                SetRow(
                    modifier = Modifier.supersetBar(superset?.color),
                    number = numbered.number,
                    summary = formatters.getValue(exercise.weightUnits).format(numbered.set, exercise.type),
                    onClick = onClick,
                    isPersonalRecord = numbered.set.isPersonalRecord,
                    isSelected = exercise.isSelected,
                    onLongClick = onLongClick,
                    onLongClickLabel = selectLabel,
                )
            }
        }
    }
}

@Composable
private fun ExerciseHeader(
    exercise: HomeExerciseUi,
    showProgress: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    longClickLabel: String,
) {
    val colors = MaterialTheme.colorScheme
    // The superset is said as well as shown: colour is never the only sign.
    val membership = supersetMembership(exercise.superset)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(if (exercise.isSelected) colors.primaryContainer else Color.Transparent)
                .supersetBar(exercise.superset?.color)
                .let { if (exercise.superset != null) it.testTag(supersetBarTag(exercise.exerciseId)) else it }
                .combinedClickable(
                    role = Role.Button,
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onLongClickLabel = longClickLabel,
                ).semantics {
                    selected = exercise.isSelected
                    if (membership != null) stateDescription = membership
                },
    ) {
        Box {
            SectionHeader(title = exercise.name)
            if (showProgress) {
                ProgressCount(
                    progress = exercise.progress,
                    modifier = Modifier.align(Alignment.TopEnd).padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
                )
            }
        }
        if (exercise.categoryName != null || exercise.categoryColor != null) {
            Row(
                modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                if (exercise.categoryColor != null) CategoryMarker(color = Color(exercise.categoryColor))
                if (exercise.categoryName != null) {
                    Text(
                        text = exercise.categoryName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
