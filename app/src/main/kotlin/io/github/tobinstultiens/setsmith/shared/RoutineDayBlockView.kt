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

/** An exercise of a routine day as the picker's routine view lists it: [id] is the routine exercise's own id. */
data class RoutineDayExerciseUi(
    val id: Long,
    val exerciseId: Long,
    val name: String,
    val categoryColor: Int,
    val setCount: Int,
    val plan: ExercisePlanUi? = null,
)

/** A routine day as the picker's routine view lists it. */
data class RoutineDayUi(
    val id: Long,
    val name: String,
    val exercises: List<RoutineDayExerciseUi>,
)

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
            Row(
                modifier = Modifier.weight(1f).heightIn(min = Spacing.MinTouchTarget),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoutineDayName(day.name)
            }
            LogAllButton(
                onClick = { onLogAll(day.id) },
                enabled = day.exercises.isNotEmpty(),
                modifier = Modifier.testTag(routineLogAllTag(day.id)),
            )
        }
        RoutineBlockRule()
        if (day.exercises.isEmpty()) RoutineDayEmptyText(stringResource(R.string.picker_routine_day_empty))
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
                RoutineExerciseSummary(exercise.categoryColor, exercise.name, exercise.setCount, exercise.plan)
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
