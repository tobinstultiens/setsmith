package io.github.tobinstultiens.setsmith.feature.routines

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.CopyNaming
import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineContents
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDeletion
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineDayRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopyRoutineResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopyRoutineUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineDayResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineUseCase
import io.github.tobinstultiens.setsmith.navigation.RoutineKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A day of the routine: its name and how many exercises it has. */
data class RoutineDayRow(
    val id: Long,
    val name: String,
    val exerciseCount: Int,
)

/**
 * What deleting the routine removes, as counted when the confirmation opened. [countsChanged] is true when a
 * confirmed delete found other numbers and the user has to confirm the new ones.
 */
data class RoutineDeletionUi(
    val contents: RoutineContents,
    val countsChanged: Boolean,
)

/**
 * One routine (RTN-01): its notes and its days in their order. [draft] is set while the name and notes dialog is
 * open, [dayDraft] while the "Add day" dialog is, [deletion] while the delete confirmation is. [copyFailed] is set
 * when a copy could not be given a free name. [openRoutineId] is a copy just made, to be opened; the screen opens it
 * and calls `onRoutineOpened`. [isFinished] turns true once the routine is deleted or found missing; the screen
 * then closes.
 */
data class RoutineUiState(
    val isLoading: Boolean = true,
    val name: String = "",
    val notes: String = "",
    val days: List<RoutineDayRow> = emptyList(),
    val draft: RoutineDraftUi? = null,
    val dayDraft: DayDraftUi? = null,
    val deletion: RoutineDeletionUi? = null,
    val copyFailed: Boolean = false,
    val openRoutineId: Long? = null,
    val isFinished: Boolean = false,
)

/**
 * Shows one routine and changes it: name and notes, its days (add, reorder) and the routine as a whole (copy,
 * delete). Every change is stored at once. Open dialogs are kept in the [SavedStateHandle], so they survive rotation
 * and the app being killed. Reorders run one at a time, each as one write.
 */
@HiltViewModel(assistedFactory = RoutineViewModel.Factory::class)
class RoutineViewModel
    @AssistedInject
    constructor(
        @Assisted private val key: RoutineKey,
        private val routines: RoutineRepository,
        private val days: RoutineDayRepository,
        private val saveRoutine: SaveRoutineUseCase,
        private val saveDay: SaveRoutineDayUseCase,
        private val copyRoutine: CopyRoutineUseCase,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private val draft = RoutineDraftHolder(savedState, prefix = "edit")
        private val dayDraft = DayDraftHolder(savedState)
        private var writing: Job? = null
        private val ordering = Mutex()

        private data class Dialogs(
            val draft: RoutineDraftUi?,
            val dayDraft: DayDraftUi?,
            val deletion: RoutineDeletionUi?,
            val copyFailed: Boolean,
            val openRoutineId: Long?,
        )

        private val dialogs: Flow<Dialogs> =
            combine(
                draft.ui(key.routineId, routines.observeRoutines().map { all -> all.map { it.routine } }),
                dayDraft.ui,
                combine(
                    savedState.getStateFlow<IntArray?>(KEY_DELETION, null),
                    savedState.getStateFlow(KEY_DELETION_CHANGED, false),
                ) { counts, changed -> counts?.let { RoutineDeletionUi(RoutineContents(it[0], it[1]), changed) } },
                savedState.getStateFlow(KEY_COPY_FAILED, false),
                savedState.getStateFlow<Long?>(KEY_OPEN, null),
                ::Dialogs,
            )

        val uiState: StateFlow<RoutineUiState> =
            combine(
                routines.observeRoutine(key.routineId),
                days.observeDays(key.routineId),
                dialogs,
                savedState.getStateFlow(KEY_FINISHED, false),
            ) { routine, days, dialogs, finished ->
                RoutineUiState(
                    isLoading = false,
                    name = routine?.name.orEmpty(),
                    notes = routine?.notes.orEmpty(),
                    days = days.map { RoutineDayRow(it.day.id, it.day.name, it.exerciseCount) },
                    draft = dialogs.draft,
                    dayDraft = dialogs.dayDraft,
                    deletion = dialogs.deletion,
                    copyFailed = dialogs.copyFailed,
                    openRoutineId = dialogs.openRoutineId,
                    // A routine deleted elsewhere (a stale back stack) has nothing to show.
                    isFinished = finished || routine == null,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RoutineUiState())

        fun onEditClick() {
            write {
                val routine = routines.observeRoutine(key.routineId).first() ?: return@write
                if (!draft.isOpen) draft.open(routine.name, routine.notes)
            }
        }

        fun onNameChange(name: String) = draft.onNameChange(name)

        fun onNotesChange(notes: String) = draft.onNotesChange(notes)

        fun onDismissDraft() = draft.close()

        /** Stores the name and notes; a name that is not accepted is shown as the field's error. */
        fun onSaveDraft() {
            val name = draft.name ?: return
            val notes = draft.notes
            write {
                when (saveRoutine(key.routineId, name, notes)) {
                    is SaveRoutineResult.Saved, SaveRoutineResult.NotFound -> draft.close()
                    is SaveRoutineResult.InvalidName -> draft.markEdited()
                }
            }
        }

        fun onAddDayClick() {
            if (dayDraft.name == null) dayDraft.open("")
        }

        fun onDayNameChange(name: String) = dayDraft.onNameChange(name)

        fun onDismissDayDraft() = dayDraft.close()

        /** Adds the day after the others; an empty name is shown as the field's error. */
        fun onSaveDay() {
            val name = dayDraft.name ?: return
            write {
                when (saveDay(key.routineId, SaveRoutineDayUseCase.NEW_DAY, name)) {
                    is SaveRoutineDayResult.Saved, SaveRoutineDayResult.NotFound -> dayDraft.close()
                    SaveRoutineDayResult.EmptyName -> dayDraft.markEdited()
                }
            }
        }

        /** Stores the days in the order [ids] (a drop), as one write. */
        fun onReorderDays(ids: List<Long>) {
            viewModelScope.launch { ordering.withLock { days.reorderDays(key.routineId, ids) } }
        }

        /** Moves the day [id] [by] places (negative is up), for TalkBack's move actions. */
        fun onMoveDay(
            id: Long,
            by: Int,
        ) {
            viewModelScope.launch {
                ordering.withLock {
                    val ids = days.observeDays(key.routineId).first().map { it.day.id }
                    val from = ids.indexOf(id)
                    val moved = ListOrdering.move(ids, from, from + by)
                    if (moved != ids) days.reorderDays(key.routineId, moved)
                }
            }
        }

        /** Copies the routine with its days and exercises under a free name made by [naming], and opens the copy. */
        fun onCopy(naming: CopyNaming) {
            write {
                when (val result = copyRoutine(key.routineId, naming)) {
                    is CopyRoutineResult.Copied -> savedState[KEY_OPEN] = result.id
                    CopyRoutineResult.NameTaken -> savedState[KEY_COPY_FAILED] = true
                    CopyRoutineResult.NotFound -> savedState[KEY_FINISHED] = true
                }
            }
        }

        fun onCopyFailedShown() {
            savedState[KEY_COPY_FAILED] = false
        }

        fun onRoutineOpened() {
            savedState[KEY_OPEN] = null
        }

        /** Counts the routine's days and exercises and opens the delete confirmation with those numbers. */
        fun onDeleteClick() {
            write {
                val contents = routines.getRoutineContents(key.routineId)
                if (contents == null) savedState[KEY_FINISHED] = true else showDeletion(contents, countsChanged = false)
            }
        }

        /**
         * Deletes the routine with exactly the days and exercises the confirmation showed. If they changed
         * meanwhile, nothing is deleted and the confirmation shows the new numbers instead.
         */
        fun onConfirmDelete() {
            val shown = savedState.get<IntArray>(KEY_DELETION)?.let { RoutineContents(it[0], it[1]) } ?: return
            write {
                when (val result = routines.deleteRoutine(key.routineId, shown)) {
                    is RoutineDeletion.Deleted, RoutineDeletion.NotFound -> {
                        onDismissDelete()
                        savedState[KEY_FINISHED] = true
                    }

                    is RoutineDeletion.Changed -> {
                        showDeletion(result.current, countsChanged = true)
                    }
                }
            }
        }

        fun onDismissDelete() {
            savedState[KEY_DELETION] = null
            savedState[KEY_DELETION_CHANGED] = false
        }

        private fun showDeletion(
            contents: RoutineContents,
            countsChanged: Boolean,
        ) {
            savedState[KEY_DELETION_CHANGED] = countsChanged
            savedState[KEY_DELETION] = intArrayOf(contents.dayCount, contents.exerciseCount)
        }

        /** Runs one write at a time and none after finishing, so a double tap cannot save, copy or delete twice. */
        private fun write(block: suspend () -> Unit) {
            if (writing?.isActive == true || savedState.get<Boolean>(KEY_FINISHED) == true) return
            writing = viewModelScope.launch { block() }
        }

        @AssistedFactory
        interface Factory {
            fun create(key: RoutineKey): RoutineViewModel
        }

        private companion object {
            const val KEY_DELETION = "deletion"
            const val KEY_DELETION_CHANGED = "deletionChanged"
            const val KEY_COPY_FAILED = "copyFailed"
            const val KEY_OPEN = "openRoutine"
            const val KEY_FINISHED = "finished"
        }
    }
