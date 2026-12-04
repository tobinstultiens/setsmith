package io.github.tobinstultiens.setsmith.feature.routines

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewExercise
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.shared.SupersetLabel
import java.time.LocalDate

/**
 * The review "Log all" opens (RTN-03): the routine day [dayName]'s exercises in its order with their sets, to be
 * logged to [date]. [tickedCount] sets are ticked; [hasMissing] is true while a ticked set lacks a value, which
 * blocks saving ([canSave]). [editor] is set while a set's values are being changed. [isLogged] turns true once the
 * sets were logged, until the screen has gone home and calls `onLoggedShown`. [nothingLogged] is set when nothing
 * could be logged (the exercises were deleted meanwhile), until the screen has said so. [saveFailed] is true after a
 * log the storage refused, which changed nothing, until the review is changed or logged again.
 */
data class LogRoutineDayUiState(
    val isLoading: Boolean = true,
    val date: LocalDate = LocalDate.MIN,
    val dayName: String = "",
    val exercises: List<LogExerciseUi> = emptyList(),
    val tickedCount: Int = 0,
    val hasMissing: Boolean = false,
    val canSave: Boolean = false,
    val isSaving: Boolean = false,
    val editor: LogSetEditorUi? = null,
    val isLogged: Boolean = false,
    val nothingLogged: Boolean = false,
    val saveFailed: Boolean = false,
)

/**
 * An exercise of the review: its place in the review ([index]), its name and type, the unit its weights are shown in,
 * the [superset] of the routine day it is in, and its [sets]. Without sets nothing is logged for it.
 */
data class LogExerciseUi(
    val index: Int,
    val routineExerciseId: Long,
    val exerciseId: Long,
    val name: String,
    val type: ExerciseType,
    val weightUnits: UnitSystem,
    val sets: List<LogSetUi>,
    val superset: SupersetLabel? = null,
) {
    val isAllTicked: Boolean get() = sets.isNotEmpty() && sets.all { it.isTicked }
    val isNoneTicked: Boolean get() = sets.none { it.isTicked }
}

/** A set of the review: its [values] as they will be logged, whether it is ticked and whether it lacks a value. */
data class LogSetUi(
    val index: Int,
    val values: PredefinedSetValues,
    val isTicked: Boolean,
    val isMissing: Boolean,
) {
    val number: Int get() = index + 1
}

/**
 * The editor of the set [setIndex] of the exercise [exerciseIndex]: the same entry fields as the predefined sets
 * editor, in the exercise's unit. "Done" stores [entry] in the review.
 */
data class LogSetEditorUi(
    val exerciseIndex: Int,
    val setIndex: Int,
    val exerciseName: String,
    val type: ExerciseType,
    val weightUnits: UnitSystem,
    val weightIncrement: Double,
    val entry: PredefinedSetEntryUi,
    val isMissing: Boolean,
) {
    val number: Int get() = setIndex + 1
}

/** What the review can ask for. */
data class LogRoutineDayActions(
    val onBack: () -> Unit = {},
    val onExerciseTickChange: (exerciseIndex: Int, ticked: Boolean) -> Unit = { _, _ -> },
    val onSetTickChange: (exerciseIndex: Int, setIndex: Int, ticked: Boolean) -> Unit = { _, _, _ -> },
    val onSetClick: (exerciseIndex: Int, setIndex: Int) -> Unit = { _, _ -> },
    val editor: SetEntryActions = SetEntryActions(),
    val onEditorDone: () -> Unit = {},
    val onEditorDismiss: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onNothingLoggedShown: () -> Unit = {},
)

/**
 * The review as text, so its ticks and edits are kept in the `SavedStateHandle` across rotation and the process
 * being killed: one line per exercise (`routineExerciseId;exerciseId;sets`), its sets separated by `|`, each
 * `ticked,weightKg,reps,distanceMetres,distanceUnit,durationSeconds` with an empty field for a blank value.
 */
internal object LogReviewCodec {
    fun encode(review: List<LogReviewExercise>): String =
        review.joinToString("\n") { exercise ->
            val sets = exercise.sets.joinToString("|") { (if (it.isTicked) "1," else "0,") + encodeValues(it.values) }
            "${exercise.routineExerciseId};${exercise.exerciseId};$sets"
        }

    fun decode(text: String): List<LogReviewExercise> =
        if (text.isEmpty()) {
            emptyList()
        } else {
            text.split("\n").map { line ->
                val (routineExerciseId, exerciseId, sets) = line.split(";")
                LogReviewExercise(
                    routineExerciseId = routineExerciseId.toLong(),
                    exerciseId = exerciseId.toLong(),
                    sets =
                        if (sets.isEmpty()) {
                            emptyList()
                        } else {
                            sets.split("|").map { LogReviewSet(decodeValues(it.substringAfter(',')), it[0] == '1') }
                        },
                )
            }
        }

    fun encodeValues(values: PredefinedSetValues): String =
        listOf(
            values.weightKg?.toString(),
            values.reps?.toString(),
            values.distanceMetres?.toString(),
            values.distanceUnit?.name,
            values.durationSeconds?.toString(),
        ).joinToString(",") { it.orEmpty() }

    fun decodeValues(text: String): PredefinedSetValues {
        val fields = text.split(",")
        return PredefinedSetValues(
            weightKg = fields[0].toDoubleOrNull(),
            reps = fields[1].toIntOrNull(),
            distanceMetres = fields[2].toDoubleOrNull(),
            distanceUnit = fields[3].takeIf { it.isNotEmpty() }?.let(DistanceUnit::valueOf),
            durationSeconds = fields[4].toLongOrNull(),
        )
    }
}
