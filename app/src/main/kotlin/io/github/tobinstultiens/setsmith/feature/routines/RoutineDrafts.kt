package io.github.tobinstultiens.setsmith.feature.routines

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineRules
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * The name and notes typed in the routine dialog. [nameError] is the error to show under the name: a taken name as
 * soon as it is typed, an empty name once the field has been edited or Save was tapped.
 */
data class RoutineDraftUi(
    val isNew: Boolean,
    val name: String,
    val notes: String,
    val nameError: RoutineNameError?,
    val canSave: Boolean,
)

/** The name typed in the day dialog; [showError] once an empty name was edited or saved. */
data class DayDraftUi(
    val name: String,
    val showError: Boolean,
) {
    val canSave: Boolean get() = RoutineRules.isDayNameValid(name)
}

/**
 * An open routine dialog (create, or edit name and notes), kept in the [SavedStateHandle] under [prefix] so it
 * survives rotation and the app being killed. Closed while the name is null.
 */
internal class RoutineDraftHolder(
    private val savedState: SavedStateHandle,
    private val prefix: String,
) {
    private val nameKey = "${prefix}Name"
    private val notesKey = "${prefix}Notes"
    private val editedKey = "${prefix}NameEdited"

    val isOpen: Boolean get() = savedState.get<String>(nameKey) != null
    val name: String? get() = savedState.get<String>(nameKey)
    val notes: String get() = savedState.get<String>(notesKey).orEmpty()

    fun open(
        name: String,
        notes: String,
    ) {
        savedState[notesKey] = notes
        savedState[editedKey] = false
        // Written last: its presence marks the dialog as open.
        savedState[nameKey] = name
    }

    fun close() {
        savedState[nameKey] = null
        savedState[notesKey] = null
        savedState[editedKey] = false
    }

    fun onNameChange(name: String) {
        if (!isOpen || name == this.name) return
        savedState[nameKey] = name
        savedState[editedKey] = true
    }

    fun onNotesChange(notes: String) {
        if (isOpen) savedState[notesKey] = notes
    }

    /** Shows the name's error even when the field was not edited (after a Save that was refused). */
    fun markEdited() {
        savedState[editedKey] = true
    }

    /** The dialog as shown for the routine [routineId] (0 for a new one) among [routines]; null while closed. */
    fun ui(
        routineId: Long,
        routines: Flow<List<Routine>>,
    ): Flow<RoutineDraftUi?> =
        combine(
            savedState.getStateFlow<String?>(nameKey, null),
            savedState.getStateFlow<String?>(notesKey, null),
            savedState.getStateFlow(editedKey, false),
            routines,
        ) { name, notes, edited, all ->
            name?.let {
                val error = RoutineRules.nameError(it, routineId, all)
                RoutineDraftUi(
                    isNew = routineId == NEW_ROUTINE_ID,
                    name = it,
                    notes = notes.orEmpty(),
                    nameError = error.takeIf { e -> e == RoutineNameError.TAKEN || edited },
                    canSave = error == null,
                )
            }
        }

    private companion object {
        const val NEW_ROUTINE_ID = 0L
    }
}

/** An open day dialog (add a day, or rename one), kept in the [SavedStateHandle] like [RoutineDraftHolder]. */
internal class DayDraftHolder(
    private val savedState: SavedStateHandle,
) {
    val name: String? get() = savedState.get<String>(KEY_NAME)

    fun open(name: String) {
        savedState[KEY_EDITED] = false
        savedState[KEY_NAME] = name
    }

    fun close() {
        savedState[KEY_NAME] = null
        savedState[KEY_EDITED] = false
    }

    fun onNameChange(name: String) {
        if (this.name == null || name == this.name) return
        savedState[KEY_NAME] = name
        savedState[KEY_EDITED] = true
    }

    fun markEdited() {
        savedState[KEY_EDITED] = true
    }

    val ui: Flow<DayDraftUi?> =
        combine(
            savedState.getStateFlow<String?>(KEY_NAME, null),
            savedState.getStateFlow(KEY_EDITED, false),
        ) { name, edited -> name?.let { DayDraftUi(it, showError = edited && !RoutineRules.isDayNameValid(it)) } }

    private companion object {
        const val KEY_NAME = "dayName"
        const val KEY_EDITED = "dayNameEdited"
    }
}
