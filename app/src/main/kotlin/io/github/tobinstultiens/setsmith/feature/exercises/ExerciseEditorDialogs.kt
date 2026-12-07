package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitChangeMode
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog

@Composable
internal fun TypeChangeConfirmation(
    change: PendingTypeChange,
    actions: ExerciseEditorActions,
) {
    val impact = change.impact
    val locale = currentLocale()
    val fields = impact.removedFields.map { stringResource(it.label()) }
    val fieldText =
        when (fields.size) {
            2 -> stringResource(R.string.exercise_field_list_two, fields[0], fields[1])
            else -> fields.firstOrNull().orEmpty()
        }.replaceFirstChar { it.titlecase(locale) }
    val affected = pluralStringResource(R.plurals.exercise_logged_sets, impact.affectedSets, impact.affectedSets)
    val parts =
        buildList {
            if (change.countsChanged) add(stringResource(R.string.exercise_counts_changed))
            // A change that only deletes goals touches no logged set.
            if (impact.affectedSets > 0) add(stringResource(R.string.exercise_type_change_removed, fieldText, affected))
            if (impact.deletedSets > 0) {
                val deleted = pluralStringResource(R.plurals.exercise_sets, impact.deletedSets, impact.deletedSets)
                add(
                    stringResource(
                        R.string.exercise_type_change_deleted,
                        deleted.replaceFirstChar { it.titlecase(locale) },
                    ),
                )
            }
            if (impact.deletedComments > 0) {
                val comments =
                    pluralStringResource(
                        R.plurals.exercise_set_comments,
                        impact.deletedComments,
                        impact.deletedComments,
                    )
                add(
                    stringResource(
                        R.string.exercise_type_change_comments,
                        comments.replaceFirstChar { it.titlecase(locale) },
                    ),
                )
            }
            if (impact.deletedGoals > 0) {
                add(
                    pluralStringResource(
                        R.plurals.goals_deleted_by_type_change,
                        impact.deletedGoals,
                        impact.deletedGoals,
                    ),
                )
            }
            add(stringResource(R.string.exercise_type_change_final))
        }
    ConfirmationDialog(
        title = stringResource(R.string.exercise_type_change_title, stringResource(impact.to.label())),
        message = parts.joinToString("\n\n"),
        confirmLabel = stringResource(R.string.exercise_type_change_confirm),
        dismissLabel = stringResource(R.string.exercise_cancel),
        onConfirm = actions.onConfirmTypeChange,
        onDismiss = actions.onDismissTypeChange,
    )
}

/** Asks whether to convert the logged weights or keep their numbers, with the worked example from the issue. */
@Composable
internal fun WeightUnitQuestion(
    change: PendingUnitChange,
    actions: ExerciseEditorActions,
) {
    val locale = currentLocale()
    val format = remember(locale) { weightFormat(locale) }
    val fromLabel = stringResource(change.from.weightLabel())
    val toLabel = stringResource(change.to.weightLabel())
    val example = format.format(change.example)
    val message =
        listOf(
            stringResource(R.string.exercise_unit_change_message),
            stringResource(
                R.string.exercise_unit_change_convert_example,
                example,
                fromLabel,
                format.format(change.convertedExample),
                toLabel,
            ),
            stringResource(R.string.exercise_unit_change_keep_example, example, fromLabel, toLabel),
        ).joinToString("\n\n")
    AlertDialog(
        onDismissRequest = actions.onDismissWeightUnitChange,
        title = { Text(stringResource(R.string.exercise_unit_change_title, toLabel)) },
        text = { Text(message) },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = { actions.onChooseWeightUnitMode(WeightUnitChangeMode.CONVERT) }) {
                    Text(stringResource(R.string.exercise_unit_change_convert))
                }
                TextButton(onClick = { actions.onChooseWeightUnitMode(WeightUnitChangeMode.KEEP_NUMBERS) }) {
                    Text(stringResource(R.string.exercise_unit_change_keep))
                }
                TextButton(onClick = actions.onDismissWeightUnitChange) {
                    Text(stringResource(R.string.exercise_cancel))
                }
            }
        },
    )
}

@Composable
internal fun DeleteConfirmation(
    name: String,
    deletion: PendingExerciseDeletion,
    actions: ExerciseEditorActions,
) {
    val count = deletion.contents.setCount
    val locale = currentLocale()
    val sets =
        pluralStringResource(
            R.plurals.exercise_logged_sets,
            count,
            count,
        ).replaceFirstChar { it.titlecase(locale) }
    val routines = deletion.contents.routineCount
    // An exercise in routines also leaves them (EXR-03, an addition to the wording of EXR-01).
    val goals = deletion.contents.goalCount
    // Goals (PRG-07) are deleted with the exercise; they are named only when there are some.
    val message =
        stringResource(R.string.exercise_delete_message, sets) +
            if (routines > 0) {
                "\n\n" + pluralStringResource(R.plurals.exercise_delete_routines, routines, routines)
            } else {
                ""
            } +
            if (goals > 0) {
                "\n\n" + pluralStringResource(R.plurals.goals_deleted_with_exercise, goals, goals)
            } else {
                ""
            }
    ConfirmationDialog(
        title = stringResource(R.string.exercise_delete_title, name),
        message =
            if (deletion.countsChanged) {
                stringResource(R.string.exercise_counts_changed) + "\n\n" + message
            } else {
                message
            },
        confirmLabel = stringResource(R.string.exercise_delete),
        dismissLabel = stringResource(R.string.exercise_cancel),
        onConfirm = actions.onConfirmDelete,
        onDismiss = actions.onDismissDelete,
    )
}
