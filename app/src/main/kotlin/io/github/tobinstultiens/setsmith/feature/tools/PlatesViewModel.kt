package io.github.tobinstultiens.setsmith.feature.tools

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.DefaultPlates
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateError
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateRules
import io.github.tobinstultiens.setsmith.core.domain.model.Plate
import io.github.tobinstultiens.setsmith.core.domain.repository.PlateRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.navigation.PlatesKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Drives the plate list (TLS-03): the plates of one unit, switched on and off in the list, changed and added in an
 * editor, custom ones deleted, and the default set of the unit restored after a question. Whether a plate may be
 * stored is `PlateRules`' answer, here (to show the error in the editor) and again in the repository's transaction.
 * The unit shown, the open editor with what is typed, and the open question are kept in [SavedStateHandle], so they
 * survive rotation and the app being killed.
 */
@HiltViewModel(assistedFactory = PlatesViewModel.Factory::class)
class PlatesViewModel
    @AssistedInject
    constructor(
        @Assisted key: PlatesKey,
        private val savedState: SavedStateHandle,
        settings: SettingsRepository,
        private val plates: PlateRepository,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(key: PlatesKey): PlatesViewModel
        }

        private val chosenUnit = savedState.getStateFlow(KEY_UNIT, key.unit?.name)
        private val editing = savedState.getStateFlow<Long?>(KEY_EDITING, null)
        private val weight = savedState.getStateFlow(KEY_WEIGHT, 0.0)
        private val quantity = savedState.getStateFlow(KEY_QUANTITY, DefaultPlates.DEFAULT_QUANTITY)
        private val color = savedState.getStateFlow(KEY_COLOR, PlateRules.palette.first())
        private val error = savedState.getStateFlow<String?>(KEY_ERROR, null)
        private val isRestoreOpen = savedState.getStateFlow(KEY_RESTORE, false)

        private val unit =
            combine(chosenUnit, settings.unitSystem) { chosen, app ->
                chosen?.let { name -> UnitSystem.entries.firstOrNull { it.name == name } } ?: app
            }

        val uiState: StateFlow<PlatesUiState> =
            combine(
                combine(unit, plates.observePlates(), isRestoreOpen, ::Triple),
                combine(editing, weight, quantity, color, error) { id, typed, count, chosen, problem ->
                    EditorInputs(id, typed, count, chosen, problem)
                },
            ) { (unit, all, restoreOpen), inputs ->
                PlatesUiState(
                    isLoading = false,
                    unit = unit,
                    plates = PlateRules.listed(all, unit),
                    editor = inputs.toUi(all),
                    isRestoreConfirmOpen = restoreOpen,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), PlatesUiState())

        private class EditorInputs(
            val id: Long?,
            val weight: Double,
            val quantity: Int,
            val color: Int,
            val error: String?,
        ) {
            /** The editor, or null when none is open or the plate it was open on is gone. */
            fun toUi(all: List<Plate>): PlateEditorUi? {
                val stored = all.firstOrNull { it.id == id }
                val isOpen = id == NEW || (id != null && stored != null)
                if (!isOpen) return null
                val own = stored?.color?.takeIf { it !in PlateRules.palette }
                return PlateEditorUi(
                    plateId = stored?.id,
                    weight = weight,
                    quantity = quantity,
                    color = color,
                    colors = PlateRules.palette + listOfNotNull(own),
                    canDelete = stored != null && !stored.isDefault,
                    error = error?.let { name -> PlateError.entries.firstOrNull { it.name == name } },
                )
            }
        }

        /** Shows the plates of [unit]. */
        fun onUnitChange(unit: UnitSystem) {
            savedState[KEY_UNIT] = unit.name
        }

        /** Switches the plate [id] on or off; a plate that is off is not used by the calculator. */
        fun onEnabledChange(
            id: Long,
            isEnabled: Boolean,
        ) {
            val plate = uiState.value.plates.firstOrNull { it.id == id } ?: return
            viewModelScope.launch { plates.updatePlate(plate.copy(isEnabled = isEnabled)) }
        }

        /** Opens the editor on the plate [id]. */
        fun onEditClick(id: Long) {
            val plate = uiState.value.plates.firstOrNull { it.id == id } ?: return
            openEditor(plate.id, plate.weight, plate.quantity, plate.color)
        }

        /** Opens the editor for a new plate of the unit shown. */
        fun onAddClick() {
            val state = uiState.value
            val all = state.plates
            openEditor(NEW, 0.0, DefaultPlates.DEFAULT_QUANTITY, PlateRules.newPlateColor(all, state.unit))
        }

        private fun openEditor(
            id: Long,
            weight: Double,
            quantity: Int,
            color: Int,
        ) {
            savedState[KEY_WEIGHT] = weight
            savedState[KEY_QUANTITY] = quantity
            savedState[KEY_COLOR] = color
            savedState[KEY_ERROR] = null
            savedState[KEY_EDITING] = id
        }

        fun onWeightChange(value: Double) {
            savedState[KEY_WEIGHT] = value.coerceAtLeast(0.0)
            savedState[KEY_ERROR] = null
        }

        fun onQuantityChange(value: Double) {
            savedState[KEY_QUANTITY] = value.roundToInt().coerceIn(0, PlateRules.MAX_QUANTITY)
            savedState[KEY_ERROR] = null
        }

        fun onColorChange(value: Int) {
            savedState[KEY_COLOR] = value
            savedState[KEY_ERROR] = null
        }

        fun onEditorDismiss() {
            savedState[KEY_EDITING] = null
            savedState[KEY_ERROR] = null
        }

        /**
         * Stores the plate of the editor when `PlateRules` allows it and closes the editor; otherwise the editor stays
         * open with the reason. A new plate is a custom plate of the unit shown.
         */
        fun onEditorSave() {
            val id = editing.value ?: return
            viewModelScope.launch {
                val unit = unit.first()
                val all = plates.observePlates().first()
                val stored = all.firstOrNull { it.id == id }
                if (id != NEW && stored == null) return@launch onEditorDismiss()
                val plate =
                    PlateRules.normalized(
                        (stored ?: Plate(weight = 0.0, unit = unit, color = 0, quantity = 0)).copy(
                            weight = weight.value,
                            quantity = quantity.value,
                            color = color.value,
                        ),
                    )
                val problem = PlateRules.error(plate, all, currentColor = stored?.color)
                val saved =
                    problem == null &&
                        if (stored == null) plates.addPlate(plate) != null else plates.updatePlate(plate)
                if (saved) {
                    onEditorDismiss()
                } else {
                    // Refused by the rules here, or by the repository after another change: say why.
                    val now = plates.observePlates().first()
                    savedState[KEY_ERROR] =
                        (problem ?: PlateRules.error(plate, now, stored?.color) ?: PlateError.DUPLICATE_WEIGHT).name
                }
            }
        }

        /** Deletes the custom plate of the editor and closes it; a default plate is only ever switched off. */
        fun onEditorDelete() {
            val id = editing.value?.takeIf { it != NEW } ?: return
            viewModelScope.launch {
                plates.deletePlate(id)
                onEditorDismiss()
            }
        }

        fun onRestoreClick() {
            savedState[KEY_RESTORE] = true
        }

        fun onRestoreDismiss() {
            savedState[KEY_RESTORE] = false
        }

        /** Replaces the plates of the unit shown with its default set, in one write. */
        fun onRestoreConfirm() {
            val unit = uiState.value.unit
            savedState[KEY_RESTORE] = false
            viewModelScope.launch { plates.restoreDefaults(unit) }
        }

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L

            /** [KEY_EDITING] of the editor of a new plate. */
            const val NEW = -1L
            const val KEY_UNIT = "platesUnit"
            const val KEY_EDITING = "platesEditing"
            const val KEY_WEIGHT = "platesWeight"
            const val KEY_QUANTITY = "platesQuantity"
            const val KEY_COLOR = "platesColor"
            const val KEY_ERROR = "platesError"
            const val KEY_RESTORE = "platesRestore"
        }
    }
