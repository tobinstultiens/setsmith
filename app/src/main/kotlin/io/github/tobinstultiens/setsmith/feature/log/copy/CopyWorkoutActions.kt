package io.github.tobinstultiens.setsmith.feature.log.copy

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit

/** What the copy screen does: everything but back goes to the ViewModel. */
data class CopyWorkoutActions(
    val onBack: () -> Unit = {},
    val onSetTickChange: (setId: Long, ticked: Boolean) -> Unit = { _, _ -> },
    val onExerciseTickToggle: (exerciseId: Long) -> Unit = {},
    val onSetClick: (setId: Long) -> Unit = {},
    val onCopyClick: () -> Unit = {},
    val onMessageShown: () -> Unit = {},
    val editor: CopySetEditorActions = CopySetEditorActions(),
)

/** What the editor of a copied set does; every action goes to the ViewModel. */
data class CopySetEditorActions(
    val onWeightChange: (Double) -> Unit = {},
    val onRepsChange: (Double) -> Unit = {},
    val onDistanceChange: (Double) -> Unit = {},
    val onDistanceUnitChange: (DistanceUnit) -> Unit = {},
    val onDurationChange: (Long) -> Unit = {},
    val onDone: () -> Unit = {},
    val onReset: () -> Unit = {},
    val onDismiss: () -> Unit = {},
)
