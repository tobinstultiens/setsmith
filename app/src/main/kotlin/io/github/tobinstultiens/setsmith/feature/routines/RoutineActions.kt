package io.github.tobinstultiens.setsmith.feature.routines

import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.shared.SupersetDialogActions

/** What the routine screen can ask for about the routine as a whole: switching, its name and notes, copy, delete. */
data class RoutineLevelActions(
    val onBack: () -> Unit = {},
    val onSelectRoutine: (Long) -> Unit = {},
    val onNewRoutine: () -> Unit = {},
    val onEditingChange: (Boolean) -> Unit = {},
    val onEditName: () -> Unit = {},
    val onNameChange: (String) -> Unit = {},
    val onNotesChange: (String) -> Unit = {},
    val onSaveDraft: () -> Unit = {},
    val onDismissDraft: () -> Unit = {},
    val onCopy: () -> Unit = {},
    val onCopyFailedShown: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onConfirmDelete: () -> Unit = {},
    val onDismissDelete: () -> Unit = {},
)

/** What the routine screen can ask for about the days: add, rename, copy, delete, reorder, add exercises, "Log all". */
data class DayActions(
    val onAddDay: () -> Unit = {},
    val onRenameDay: (Long) -> Unit = {},
    val onDayNameChange: (String) -> Unit = {},
    val onSaveDayName: () -> Unit = {},
    val onDismissDayName: () -> Unit = {},
    val onCopyDay: (Long) -> Unit = {},
    val onCopyDayTo: (routineId: Long) -> Unit = {},
    val onDismissCopyDay: () -> Unit = {},
    val onDayCopyShown: () -> Unit = {},
    val onDeleteDay: (Long) -> Unit = {},
    val onConfirmDeleteDay: () -> Unit = {},
    val onDismissDeleteDay: () -> Unit = {},
    val onReorderDays: (List<Long>) -> Unit = {},
    val onMoveDay: (id: Long, by: Int) -> Unit = { _, _ -> },
    val onAddExercise: (dayId: Long) -> Unit = {},
    val onAddFromWorkout: (dayId: Long) -> Unit = {},
    val onNoticeShown: () -> Unit = {},
    val onLogAll: (dayId: Long) -> Unit = {},
    val onConfirmLog: () -> Unit = {},
    val onDismissLogWarning: () -> Unit = {},
)

/**
 * What the routine screen can ask for about the exercises. [onExerciseClick] opens the exercise's training screen,
 * [onSetsClick] the predefined sets of the routine exercise; the selection and superset actions are those of RTN-03.
 */
data class ExerciseActions(
    val onExerciseClick: (DayExerciseRow) -> Unit = {},
    val onSetsClick: (routineExerciseId: Long) -> Unit = {},
    val onReorder: (dayId: Long, ids: List<Long>) -> Unit = { _, _ -> },
    val onMove: (dayId: Long, id: Long, by: Int) -> Unit = { _, _, _ -> },
    val onRemove: (Long) -> Unit = {},
    val onMoveClick: (Long) -> Unit = {},
    val onMoveTo: (dayId: Long) -> Unit = {},
    val onDismissMove: () -> Unit = {},
    val onSelectClick: (Long) -> Unit = {},
    val onToggleSelected: (Long) -> Unit = {},
    val onCloseSelection: () -> Unit = {},
    val onSupersetClick: () -> Unit = {},
    val onSupersetEdit: (supersetId: Long) -> Unit = {},
    val supersetDialogs: SupersetDialogActions = SupersetDialogActions(),
    val onSupersetRefusedShown: () -> Unit = {},
)

/** Everything the routine screen can ask for. */
data class RoutineActions(
    val routine: RoutineLevelActions = RoutineLevelActions(),
    val days: DayActions = DayActions(),
    val exercises: ExerciseActions = ExerciseActions(),
)

/** What the predefined sets of a routine exercise can ask for (RTN-02). */
data class PredefinedSetsActions(
    val onBack: () -> Unit = {},
    val entry: SetEntryActions = SetEntryActions(),
    val plan: PlanFormActions = PlanFormActions(),
    val onAdd: () -> Unit = {},
    val onClear: () -> Unit = {},
    val onSetClick: (Long) -> Unit = {},
    val onUpdate: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onConfirmDelete: () -> Unit = {},
    val onDismissDelete: () -> Unit = {},
    val onReorder: (List<Long>) -> Unit = {},
    val onMove: (id: Long, by: Int) -> Unit = { _, _ -> },
)

/**
 * What the plan form of a routine's set does besides its values (EFF-04): the two reps values typed and stepped, the
 * effort target, a drop toggle, and "Use for all sets" with its confirmation.
 */
data class PlanFormActions(
    val onRepsFromTyped: (Int?) -> Unit = {},
    val onRepsToTyped: (Int?) -> Unit = {},
    val onRepsFromStep: (Int) -> Unit = {},
    val onRepsToStep: (Int) -> Unit = {},
    val onEffortSelect: (Effort?) -> Unit = {},
    val onDropToggle: (Int) -> Unit = {},
    val onUseForAll: () -> Unit = {},
    val onConfirmUseForAll: () -> Unit = {},
    val onDismissUseForAll: () -> Unit = {},
)
