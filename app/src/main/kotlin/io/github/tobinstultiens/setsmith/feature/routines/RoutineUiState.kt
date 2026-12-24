package io.github.tobinstultiens.setsmith.feature.routines

import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetSelection
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineContents
import io.github.tobinstultiens.setsmith.shared.ExercisePlanUi
import io.github.tobinstultiens.setsmith.shared.SupersetCreateUi
import io.github.tobinstultiens.setsmith.shared.SupersetEditorUi
import io.github.tobinstultiens.setsmith.shared.SupersetLabel
import java.time.LocalDate

/** A routine of the switcher: its name, and whether the screen shows it now. */
data class RoutineChoice(
    val id: Long,
    val name: String,
    val isCurrent: Boolean,
)

/**
 * An exercise of a day: the row's own [id], the exercise's name, its category's name and colour, how many predefined
 * sets it has (RTN-02), the [superset] it is in and whether it is selected (RTN-03); the [plan] of its sets when they
 * plan a range, an effort or drops (EFF-04).
 */
data class DayExerciseRow(
    val id: Long,
    val exerciseId: Long,
    val name: String,
    val categoryName: String,
    val categoryColor: Int,
    val setCount: Int,
    val superset: SupersetLabel? = null,
    val isSelected: Boolean = false,
    val plan: ExercisePlanUi? = null,
)

/** One day as a block of the screen: its exercises in order. */
data class DayBlock(
    val id: Long,
    val name: String,
    val exercises: List<DayExerciseRow>,
)

/** Selection mode (RTN-03): how many exercises (of the day [dayId]) are selected and what "Superset" does with them. */
data class DaySelectionUi(
    val dayId: Long,
    val count: Int,
    val supersetAction: SupersetSelection,
)

/**
 * The superset dialogs (RTN-03): [create] while a new superset is named, [editor] while one is edited, and
 * [refused] once a superset change was not made because the day changed meanwhile, until the screen has said so.
 */
data class DaySupersetUi(
    val create: SupersetCreateUi? = null,
    val editor: SupersetEditorUi? = null,
    val refused: Boolean = false,
)

/** The name typed in the day dialog: [dayId] is the day being renamed, null while a day is added. */
data class DayNameUi(
    val dayId: Long?,
    val draft: DayDraftUi,
)

/** What came of copying a day to another routine (RTN-04), until the screen has said so. */
sealed interface DayCopyUi {
    /** The day [dayName] was copied to the end of the routine [routineName]. */
    data class Copied(
        val dayName: String,
        val routineName: String,
    ) : DayCopyUi

    /** The day or the routine was gone; nothing was copied. */
    data object Failed : DayCopyUi
}

/** The number of exercises deleting the day [dayId] removes, as counted when the confirmation opened. */
data class DayDeletionUi(
    val dayId: Long,
    val name: String,
    val exerciseCount: Int,
    val countsChanged: Boolean,
)

/**
 * What deleting the routine removes, as counted when the confirmation opened. [countsChanged] is true when a
 * confirmed delete found other numbers and the user has to confirm the new ones.
 */
data class RoutineDeletionUi(
    val contents: RoutineContents,
    val countsChanged: Boolean,
)

/** The question before the review of the day [dayId]: the date already has [logged] of its exercises. */
data class LogWarningUi(
    val dayId: Long,
    val logged: Int,
)

/**
 * The routine screen (RTN-01): the [routines] to switch between, the routine shown ([routineId], null when there is
 * none) with its notes and every day as a block. [isEditing] is edit mode. The open dialogs: [draft] (name and notes
 * of the routine, or of a new one), [dayName], [dayDeletion], [deletion] (of the routine), [movingId] (the exercise
 * that is asked which day to move to), [copyingDayId] (the day that is asked which routine to copy to), [supersets] and [logWarning]. [copyFailed] is set when a copy could not be
 * given a free name; [addedFromWorkout] is how many exercises "Add from workout" just added (0 when the day had
 * none logged); [dayCopy] is what came of copying a day; all until the screen has shown them. [openLogDayId] turns non-null when the review of that day is
 * to open, until the screen has opened it and calls `onLogOpened`.
 *
 * [date] is the day selected on the home screen (RTN-03): tapping an exercise opens its training screen on it, and
 * "Log all" logs to it.
 */
data class RoutineUiState(
    val isLoading: Boolean = true,
    val routines: List<RoutineChoice> = emptyList(),
    val routineId: Long? = null,
    val name: String = "",
    val notes: String = "",
    val days: List<DayBlock> = emptyList(),
    val isEditing: Boolean = false,
    val date: LocalDate? = null,
    val draft: RoutineDraftUi? = null,
    val dayName: DayNameUi? = null,
    val dayDeletion: DayDeletionUi? = null,
    val deletion: RoutineDeletionUi? = null,
    val movingId: Long? = null,
    val copyingDayId: Long? = null,
    val selection: DaySelectionUi? = null,
    val supersets: DaySupersetUi = DaySupersetUi(),
    val logWarning: LogWarningUi? = null,
    val openLogDayId: Long? = null,
    val copyFailed: Boolean = false,
    val addedFromWorkout: Int? = null,
    val dayCopy: DayCopyUi? = null,
) {
    /** The routines a day of the routine shown can be copied to, in the order of the switcher. */
    val otherRoutines: List<RoutineChoice> get() = routines.filter { !it.isCurrent }

    /** The days an exercise of the day [dayId] can be moved to. */
    fun otherDays(dayId: Long): List<DayBlock> = days.filter { it.id != dayId }
}
