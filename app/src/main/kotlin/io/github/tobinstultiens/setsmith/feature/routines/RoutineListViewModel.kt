package io.github.tobinstultiens.setsmith.feature.routines

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A routine in the list: its name, its notes and how many days it has. */
data class RoutineRow(
    val id: Long,
    val name: String,
    val notes: String,
    val dayCount: Int,
)

/**
 * The routine list (RTN-01), by name. [draft] is set while the "New routine" dialog is open. [openRoutineId] is a
 * routine just created, to be opened; the screen opens it and calls `onRoutineOpened`.
 */
data class RoutineListUiState(
    val isLoading: Boolean = true,
    val routines: List<RoutineRow> = emptyList(),
    val draft: RoutineDraftUi? = null,
    val openRoutineId: Long? = null,
)

/**
 * Lists the routines and creates new ones. The open dialog and a routine waiting to be opened are kept in the
 * [SavedStateHandle], so they survive rotation and the app being killed. The name rules are `RoutineRules`, checked
 * as the name is typed and again by [SaveRoutineUseCase] when it writes.
 */
@HiltViewModel
class RoutineListViewModel
    @Inject
    constructor(
        private val routines: RoutineRepository,
        private val saveRoutine: SaveRoutineUseCase,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private val draft = RoutineDraftHolder(savedState, prefix = "new")
        private var writing: Job? = null

        val uiState: StateFlow<RoutineListUiState> =
            combine(
                routines.observeRoutines(),
                draft.ui(
                    SaveRoutineUseCase.NEW_ROUTINE,
                    routines.observeRoutines().map { all ->
                        all.map { it.routine }
                    },
                ),
                savedState.getStateFlow<Long?>(KEY_OPEN, null),
            ) { all, draft, open ->
                RoutineListUiState(
                    isLoading = false,
                    routines = all.map { RoutineRow(it.routine.id, it.routine.name, it.routine.notes, it.dayCount) },
                    draft = draft,
                    openRoutineId = open,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RoutineListUiState())

        fun onAddClick() {
            if (!draft.isOpen) draft.open(name = "", notes = "")
        }

        fun onNameChange(name: String) = draft.onNameChange(name)

        fun onNotesChange(notes: String) = draft.onNotesChange(notes)

        fun onDismissDraft() = draft.close()

        /** Stores the new routine and opens it; a name that is not accepted is shown as the field's error. */
        fun onSave() {
            val name = draft.name ?: return
            val notes = draft.notes
            if (writing?.isActive == true) return
            writing =
                viewModelScope.launch {
                    when (val result = saveRoutine(SaveRoutineUseCase.NEW_ROUTINE, name, notes)) {
                        is SaveRoutineResult.Saved -> {
                            draft.close()
                            savedState[KEY_OPEN] = result.id
                        }

                        is SaveRoutineResult.InvalidName -> {
                            draft.markEdited()
                        }

                        SaveRoutineResult.NotFound -> {
                            draft.close()
                        }
                    }
                }
        }

        fun onRoutineOpened() {
            savedState[KEY_OPEN] = null
        }

        private companion object {
            const val KEY_OPEN = "openRoutine"
        }
    }
