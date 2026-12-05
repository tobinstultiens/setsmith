package io.github.tobinstultiens.setsmith.shared

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/*
 * The parts of a routine's day block that the routine screen and the exercise picker's routine view share, so the two
 * look and read alike: the rounded block, its rule, the exercise line (category dot, name, set count), the tonal
 * "Log all" and the question before it. The routine screen adds editing on top of them; the picker's view is
 * [RoutineDayBlockView].
 */

/** The test tag of the block of the day [id]. */
fun routineDayTag(id: Long) = "routine-day-$id"

/** The test tag of the "Log all" button of the day [id]. */
fun routineLogAllTag(id: Long) = "routine-day-log-$id"

/** The test tag of the row of the routine exercise [id]. */
fun routineExerciseTag(id: Long) = "routine-exercise-$id"

/** An exercise of a routine day as the picker's routine view lists it: [id] is the routine exercise's own id. */
data class RoutineDayExerciseUi(
    val id: Long,
    val exerciseId: Long,
    val name: String,
    val categoryColor: Int,
    val setCount: Int,
)

/** A routine day as the picker's routine view lists it. */
data class RoutineDayUi(
    val id: Long,
    val name: String,
    val exercises: List<RoutineDayExerciseUi>,
)

/** The rounded block of a day on the tinted page: a surface with [content] and the block's bottom padding. */
@Composable
internal fun RoutineBlockSurface(
    dayId: Long,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.Md).testTag(routineDayTag(dayId)),
        shape = RoundedCornerShape(Spacing.BlockCorner),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(bottom = Spacing.Xs + Spacing.Xs / 2), content = content)
    }
}

/** The rule under a day's header. */
@Composable
internal fun RoutineBlockRule() {
    HorizontalDivider(
        modifier = Modifier.padding(bottom = Spacing.Xs / 2),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

/** The line of a day without exercises. */
@Composable
internal fun RoutineDayEmptyText() {
    Text(
        stringResource(R.string.routine_day_no_exercises_short),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            Modifier
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg)
                .padding(top = Spacing.Sm),
    )
}

/** The name of a day in its block's header. */
@Composable
internal fun RoutineDayName(
    name: String,
    modifier: Modifier = Modifier,
) {
    Text(
        name,
        style = MaterialTheme.typography.titleMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/**
 * The tonal "Log all" of a day's header, 48 dp high: the theme's `primaryContainer` with `primary` text (Material's
 * default tonal colours come from the secondary slots, which the theme does not define, so they would be lavender).
 */
@Composable
internal fun LogAllButton(
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        colors =
            ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary,
            ),
        modifier = modifier.heightIn(min = Spacing.MinTouchTarget),
    ) {
        Text(stringResource(R.string.routine_day_log_all))
    }
}

/** What an exercise line of a day says: its category dot, its name and its set count at the end ("3 sets"). */
@Composable
internal fun RowScope.RoutineExerciseSummary(
    categoryColor: Int,
    name: String,
    setCount: Int,
) {
    CategoryMarker(color = Color(categoryColor))
    Text(
        name,
        style = MaterialTheme.typography.bodyLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
    )
    Text(
        if (setCount > 0) {
            pluralStringResource(R.plurals.routine_exercise_sets, setCount, setCount)
        } else {
            stringResource(R.string.routine_exercise_no_sets)
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}

/**
 * A day for reading and choosing, as the picker's routine view lists it: the block with the day's name and "Log all"
 * (off for a day without exercises), a rule, and the exercises as 48 dp lines. A tap on an exercise calls
 * [onExerciseClick] with its exercise id, "Log all" calls [onLogAll].
 */
@Composable
fun RoutineDayBlockView(
    day: RoutineDayUi,
    onExerciseClick: (exerciseId: Long) -> Unit,
    onLogAll: (dayId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    RoutineBlockSurface(day.id, modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = Spacing.Lg, end = Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            RoutineDayName(day.name, Modifier.weight(1f).heightIn(min = Spacing.MinTouchTarget))
            LogAllButton(
                onClick = { onLogAll(day.id) },
                enabled = day.exercises.isNotEmpty(),
                modifier = Modifier.testTag(routineLogAllTag(day.id)),
            )
        }
        RoutineBlockRule()
        if (day.exercises.isEmpty()) RoutineDayEmptyText()
        for (exercise in day.exercises) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = Spacing.MinTouchTarget)
                        .testTag(routineExerciseTag(exercise.id))
                        .clickable(role = Role.Button) { onExerciseClick(exercise.exerciseId) }
                        .semantics(mergeDescendants = true) {}
                        .padding(horizontal = Spacing.Lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
            ) {
                RoutineExerciseSummary(exercise.categoryColor, exercise.name, exercise.setCount)
            }
        }
    }
}

/**
 * The question before "Log all" when the workout of [date] already has [logged] of the day's exercises
 * ([io.github.tobinstultiens.setsmith.core.domain.usecase.CountLoggedRoutineExercisesUseCase]).
 */
@Composable
fun RoutineLogWarningDialog(
    logged: Int,
    date: LocalDate,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val locale = LocalLocale.current.platformLocale
    ConfirmationDialog(
        title = stringResource(R.string.routine_day_log_warning_title),
        message =
            pluralStringResource(
                R.plurals.routine_day_log_warning_message,
                logged,
                logged,
                dayLabel(date, locale),
            ),
        confirmLabel = stringResource(R.string.routine_day_log_anyway),
        dismissLabel = stringResource(R.string.routine_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/** [date] in the medium format of [locale], as the review's title and the question before it name the day. */
internal fun dayLabel(
    date: LocalDate,
    locale: Locale,
): String = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
