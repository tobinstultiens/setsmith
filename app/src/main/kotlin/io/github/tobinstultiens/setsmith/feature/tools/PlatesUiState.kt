package io.github.tobinstultiens.setsmith.feature.tools

import io.github.tobinstultiens.setsmith.core.domain.calc.PlateError
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateRules
import io.github.tobinstultiens.setsmith.core.domain.model.Plate
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem

/**
 * The open plate editor: a new plate when [plateId] is null, otherwise the plate with that id. [weight], [quantity] and
 * [color] are what is typed and chosen; [colors] the colours to choose from (the palette, and the plate's own colour if
 * it is not in it). [error] is what `PlateRules` said about the last save, null before a save or when it was allowed.
 * Only a custom plate ([canDelete]) can be deleted.
 */
data class PlateEditorUi(
    val plateId: Long? = null,
    val weight: Double = 0.0,
    val quantity: Int = 0,
    val color: Int = PlateRules.palette.first(),
    val colors: List<Int> = PlateRules.palette,
    val canDelete: Boolean = false,
    val error: PlateError? = null,
)

/**
 * What the plate list (TLS-03) shows: the plates of [unit], heaviest first, the open [editor] if any, and whether the
 * question "Restore the default plates?" is open.
 */
data class PlatesUiState(
    val isLoading: Boolean = true,
    val unit: UnitSystem = UnitSystem.Default,
    val plates: List<Plate> = emptyList(),
    val editor: PlateEditorUi? = null,
    val isRestoreConfirmOpen: Boolean = false,
)

/** What the plate editor can report; the defaults do nothing (previews, tests). */
data class PlateEditorActions(
    val onWeightChange: (Double) -> Unit = {},
    val onQuantityChange: (Double) -> Unit = {},
    val onColorChange: (Int) -> Unit = {},
    val onSave: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onDismiss: () -> Unit = {},
)

/** Everything the plate list can report; the defaults do nothing (previews, tests). */
data class PlatesActions(
    val onUnitChange: (UnitSystem) -> Unit = {},
    val onEnabledChange: (id: Long, isEnabled: Boolean) -> Unit = { _, _ -> },
    val onEditClick: (id: Long) -> Unit = {},
    val onAddClick: () -> Unit = {},
    val onRestoreClick: () -> Unit = {},
    val onRestoreConfirm: () -> Unit = {},
    val onRestoreDismiss: () -> Unit = {},
    val editor: PlateEditorActions = PlateEditorActions(),
)
