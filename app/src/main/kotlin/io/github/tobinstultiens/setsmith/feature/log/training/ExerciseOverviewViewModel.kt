package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseLink
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWorkout
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.navigation.ExerciseOverviewKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Drives the exercise overview: one exercise outside a workout. It reads and never logs; the only thing it can store
 * is what the notes panel stores, the exercise's notes and link, when the user edits them there. The chosen tab is
 * kept in [SavedStateHandle] (as is the open notes panel), so both survive rotation and the app being killed. The
 * History and Graph tabs have their own ViewModels, the same classes as on the training screen.
 */
@HiltViewModel(assistedFactory = ExerciseOverviewViewModel.Factory::class)
class ExerciseOverviewViewModel
    @AssistedInject
    constructor(
        @Assisted key: ExerciseOverviewKey,
        private val savedState: SavedStateHandle,
        private val exercises: ExerciseRepository,
        history: ExerciseHistoryRepository,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(key: ExerciseOverviewKey): ExerciseOverviewViewModel
        }

        private val exerciseId = key.exerciseId
        private val notesPanel = TrainingNotesPanel(exerciseId, savedState, exercises, viewModelScope)

        // Null until read: the exercise's newest workout, of which only the date is used.
        private val newest = MutableStateFlow<List<ExerciseWorkout>?>(null)
        private val tab = savedState.getStateFlow<String?>(KEY_TAB, null)

        init {
            viewModelScope.launch { newest.value = history.getHistoryPage(exerciseId, null, 1) }
        }

        val uiState: StateFlow<ExerciseOverviewUiState> =
            combine(exercises.observeExercises(), newest, tab, notesPanel.state) { all, latest, tabName, panel ->
                val exercise = all.firstOrNull { it.id == exerciseId }
                ExerciseOverviewUiState(
                    isLoading = exercise == null || latest == null,
                    exerciseName = exercise?.name.orEmpty(),
                    exerciseType = exercise?.type,
                    tab = OverviewTab.entries.firstOrNull { it.name == tabName } ?: OverviewTab.History,
                    latestDay = latest?.firstOrNull()?.date,
                    exerciseNotes = exercise?.notes.orEmpty(),
                    exerciseLink = exercise?.link.orEmpty(),
                    canOpenExerciseLink = ExerciseLink.canOpen(exercise?.link.orEmpty()),
                    notesPanel = panel,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ExerciseOverviewUiState())

        /** A tab was chosen. */
        fun onTabChange(newTab: OverviewTab) {
            savedState[KEY_TAB] = newTab.name
        }

        /** The notes action was tapped: shows the exercise's notes and link. */
        fun onNotesOpen() = notesPanel.open()

        /** The notes panel was closed; an unsaved edit is dropped. */
        fun onNotesClose() = notesPanel.close()

        /** "Edit" in the notes panel: the stored notes and link become editable in place. */
        fun onNotesEdit() = notesPanel.edit()

        fun onNotesDraftChange(notes: String) = notesPanel.onNotesChange(notes)

        fun onLinkDraftChange(link: String) = notesPanel.onLinkChange(link)

        /** Stores the edited notes and link (a refused link stores nothing) and shows them again. */
        fun onNotesSave() = notesPanel.save()

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
            const val KEY_TAB = "overviewTab"
        }
    }
