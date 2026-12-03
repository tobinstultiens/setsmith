package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseLink
import io.github.tobinstultiens.setsmith.core.domain.calc.LinkError
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * The notes panel of the training screen while it is open (EXR-03). Reading, it shows the exercise's stored notes and
 * link ([TrainingUiState.exerciseNotes], [TrainingUiState.exerciseLink]); while [isEditing] it shows [notes] and
 * [link] as typed, with [linkError] by the same rule as the exercise editor. [canSave] is false while the link is
 * refused.
 */
data class NotesPanelUi(
    val isEditing: Boolean = false,
    val notes: String = "",
    val link: String = "",
    val linkError: LinkError? = null,
) {
    val canSave: Boolean get() = linkError == null
}

/**
 * The callbacks of the notes action and its panel. [onOpenLink] is the Route's: it asks the system to show the
 * address and returns false when nothing on the device can, so the panel can say so. The panel calls it only for a
 * link that may be opened ([TrainingUiState.canOpenExerciseLink]).
 */
data class TrainingNotesActions(
    val onOpen: () -> Unit = {},
    val onClose: () -> Unit = {},
    val onEdit: () -> Unit = {},
    val onNotesChange: (String) -> Unit = {},
    val onLinkChange: (String) -> Unit = {},
    val onSave: () -> Unit = {},
    val onOpenLink: (String) -> Boolean = { false },
)

/**
 * The notes panel's state, kept in [savedState] so an open panel and what was typed in it survive rotation and the app
 * being restored. It is never opened on its own: only [open] (the top bar's notes action) opens it. Saving writes the
 * notes and the link of the exercise and nothing else (`ExerciseRepository.updateNotes`), which schedules a backup.
 */
internal class TrainingNotesPanel(
    private val exerciseId: Long,
    private val savedState: SavedStateHandle,
    private val exercises: ExerciseRepository,
    private val scope: CoroutineScope,
) {
    val state: Flow<NotesPanelUi?> =
        combine(
            savedState.getStateFlow(KEY_OPEN, false),
            savedState.getStateFlow(KEY_EDITING, false),
            savedState.getStateFlow(KEY_NOTES, ""),
            savedState.getStateFlow(KEY_LINK, ""),
        ) { open, editing, notes, link ->
            if (!open) {
                null
            } else if (editing) {
                NotesPanelUi(isEditing = true, notes = notes, link = link, linkError = ExerciseLink.error(link))
            } else {
                NotesPanelUi()
            }
        }

    fun open() {
        savedState[KEY_OPEN] = true
    }

    /** Closes the panel; an unsaved edit is dropped. */
    fun close() {
        savedState[KEY_OPEN] = false
        savedState[KEY_EDITING] = false
    }

    /** Starts editing the stored notes and link, in place. */
    fun edit() {
        scope.launch {
            val exercise = exercises.getExercise(exerciseId) ?: return@launch
            savedState[KEY_NOTES] = exercise.notes
            savedState[KEY_LINK] = exercise.link
            savedState[KEY_EDITING] = true
        }
    }

    fun onNotesChange(notes: String) {
        if (savedState.get<Boolean>(KEY_EDITING) == true) savedState[KEY_NOTES] = notes
    }

    fun onLinkChange(link: String) {
        if (savedState.get<Boolean>(KEY_EDITING) == true) savedState[KEY_LINK] = link
    }

    /** Stores the typed notes and link and goes back to reading them; a refused link stores nothing. */
    fun save() {
        if (savedState.get<Boolean>(KEY_EDITING) != true) return
        val notes = savedState.get<String>(KEY_NOTES).orEmpty()
        val link = savedState.get<String>(KEY_LINK).orEmpty()
        if (!ExerciseLink.isValid(link)) return
        scope.launch {
            exercises.updateNotes(exerciseId, notes, link)
            savedState[KEY_EDITING] = false
        }
    }

    private companion object {
        const val KEY_OPEN = "notesPanelOpen"
        const val KEY_EDITING = "notesPanelEditing"
        const val KEY_NOTES = "notesPanelNotes"
        const val KEY_LINK = "notesPanelLink"
    }
}
