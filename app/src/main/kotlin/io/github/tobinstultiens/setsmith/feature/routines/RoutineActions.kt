package io.github.tobinstultiens.setsmith.feature.routines

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit

/** What the routine list can ask for. */
data class RoutineListActions(
    val onBack: () -> Unit = {},
    val onRoutineClick: (Long) -> Unit = {},
    val onAdd: () -> Unit = {},
    val onNameChange: (String) -> Unit = {},
    val onNotesChange: (String) -> Unit = {},
    val onSave: () -> Unit = {},
    val onDismissDraft: () -> Unit = {},
)

/** What the routine screen can ask for. */
data class RoutineActions(
    val onBack: () -> Unit = {},
    val onDayClick: (Long) -> Unit = {},
    val onAddDay: () -> Unit = {},
    val onDayNameChange: (String) -> Unit = {},
    val onSaveDay: () -> Unit = {},
    val onDismissDayDraft: () -> Unit = {},
    val onReorderDays: (List<Long>) -> Unit = {},
    val onMoveDay: (id: Long, by: Int) -> Unit = { _, _ -> },
    val onEdit: () -> Unit = {},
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

/** What the routine day screen can ask for. */
data class RoutineDayActions(
    val onBack: () -> Unit = {},
    val onAddExercise: () -> Unit = {},
    val onAddFromWorkout: () -> Unit = {},
    val onNoticeShown: () -> Unit = {},
    val onExerciseClick: (Long) -> Unit = {},
    val onReorder: (List<Long>) -> Unit = {},
    val onMove: (id: Long, by: Int) -> Unit = { _, _ -> },
    val onMoveClick: (Long) -> Unit = {},
    val onMoveTo: (dayId: Long) -> Unit = {},
    val onDismissMove: () -> Unit = {},
    val onRemove: (Long) -> Unit = {},
    val onRename: () -> Unit = {},
    val onRenameChange: (String) -> Unit = {},
    val onSaveRename: () -> Unit = {},
    val onDismissRename: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onConfirmDelete: () -> Unit = {},
    val onDismissDelete: () -> Unit = {},
)

/** What the predefined sets of a routine exercise can ask for (RTN-02). */
data class PredefinedSetsActions(
    val onBack: () -> Unit = {},
    val onWeightChange: (Double?) -> Unit = {},
    val onRepsChange: (Double?) -> Unit = {},
    val onDistanceChange: (Double?) -> Unit = {},
    val onDistanceUnitChange: (DistanceUnit) -> Unit = {},
    val onDurationChange: (Long?) -> Unit = {},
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
