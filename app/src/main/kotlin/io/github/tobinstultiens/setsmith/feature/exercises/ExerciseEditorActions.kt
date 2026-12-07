package io.github.tobinstultiens.setsmith.feature.exercises

import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.SetField
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitChangeMode
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit

/** The callbacks of the exercise editor, grouped so the screen's signature stays readable. */
data class ExerciseEditorActions(
    val onBack: () -> Unit,
    val onNameChange: (String) -> Unit,
    val onNotesChange: (String) -> Unit,
    val onCategoryChange: (Long) -> Unit,
    val onMeasureToggle: (SetField) -> Unit,
    val onWeightUnitChange: (ExerciseWeightUnit) -> Unit,
    val onSave: () -> Unit,
    val onSaveAndNew: () -> Unit,
    val onConfirmTypeChange: () -> Unit,
    val onDismissTypeChange: () -> Unit,
    val onChooseWeightUnitMode: (WeightUnitChangeMode) -> Unit,
    val onDismissWeightUnitChange: () -> Unit,
    val onDelete: () -> Unit,
    val onConfirmDelete: () -> Unit,
    val onDismissDelete: () -> Unit,
    val onEquipmentToggle: (Equipment) -> Unit = {},
    val extras: ExerciseExtrasActions = ExerciseExtrasActions(),
    val newCategory: NewCategoryActions = NewCategoryActions(),
)

/**
 * The callbacks of the editor's extras (EXR-03): link, weight step, rest time, graph that opens first, the star, and
 * the open state of the new page's "More options" (UI-14).
 */
data class ExerciseExtrasActions(
    val onLinkChange: (String) -> Unit = {},
    val onIncrementChange: (Double?) -> Unit = {},
    val onRestChange: (Long) -> Unit = {},
    val onDefaultGraphChange: (GraphMetric?) -> Unit = {},
    val onFavouriteChange: (Boolean) -> Unit = {},
    val onMoreOptionsChange: (Boolean) -> Unit = {},
)

/** The callbacks of the "New" chip of the category choice and its dialog (GAP-05). */
data class NewCategoryActions(
    val onOpen: () -> Unit = {},
    val onNameChange: (String) -> Unit = {},
    val onColorChange: (Int) -> Unit = {},
    val onCreate: () -> Unit = {},
    val onDismiss: () -> Unit = {},
)

/** Callbacks that do nothing, for previews. */
internal val previewActions =
    ExerciseEditorActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
