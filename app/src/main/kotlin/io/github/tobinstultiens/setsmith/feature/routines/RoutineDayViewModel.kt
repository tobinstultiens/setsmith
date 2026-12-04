package io.github.tobinstultiens.setsmith.feature.routines

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineLogRules
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineSupersetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetSelection
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDayDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSuperset
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.PredefinedSetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineDayRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddWorkoutResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddWorkoutToRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineDayResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineDayUseCase
import io.github.tobinstultiens.setsmith.navigation.RoutineDayKey
import io.github.tobinstultiens.setsmith.shared.SupersetCreateUi
import io.github.tobinstultiens.setsmith.shared.SupersetEditorUi
import io.github.tobinstultiens.setsmith.shared.SupersetLabel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

/**
 * An exercise of the day: the row's own [id], the exercise's name, its category's name and colour, how many
 * predefined sets it has (RTN-02), the [superset] it is in and whether it is selected (RTN-03).
 */
data class DayExerciseRow(
    val id: Long,
    val exerciseId: Long,
    val name: String,
    val categoryName: String,
    val categoryColor: Int,
    val setCount: Int,
    val superset: SupersetLabel? = null,
    val isSelected: Boolean = false,
)

/** Selection mode (RTN-03): how many exercises are selected and what "Superset" does with them. */
data class DaySelectionUi(
    val count: Int,
    val supersetAction: SupersetSelection,
)

/**
 * The superset dialogs of the day (RTN-03): [create] while a new superset is named, [editor] while one is edited, and
 * [refused] once a superset change was not made because the day changed meanwhile, until the screen has said so.
 */
data class DaySupersetUi(
    val create: SupersetCreateUi? = null,
    val editor: SupersetEditorUi? = null,
    val refused: Boolean = false,
)

/** The number of exercises deleting the day removes, as counted when the confirmation opened. */
data class DayDeletionUi(
    val exerciseCount: Int,
    val countsChanged: Boolean,
)

/**
 * One day of a routine (RTN-01): its exercises in their order. [otherDays] are the routine's other days, where an
 * exercise can be moved. [renameDraft] is set while the "Rename day" dialog is open, [deletion] while the delete
 * confirmation is, [movingId] while "Move to another day" asks for the day to move that exercise to.
 * [addedFromWorkout] is how many exercises "Add from workout" just added (0 when the day had none logged), until
 * the screen has shown it and calls `onNoticeShown`. [isFinished] turns true once the day is deleted or found
 * missing; the screen then closes.
 *
 * [date] is the day selected on the home screen (RTN-03): tapping an exercise opens its training screen on it, and
 * "Log all" logs to it. [logWarning] is set while the question before the review is open: how many of the day's
 * exercises [date] already has. [openLog] turns true when the review is to open, until the screen has opened it and
 * calls `onLogOpened`. [selection] is set in selection mode.
 */
data class RoutineDayUiState(
    val isLoading: Boolean = true,
    val name: String = "",
    val exercises: List<DayExerciseRow> = emptyList(),
    val otherDays: List<RoutineDayRow> = emptyList(),
    val renameDraft: DayDraftUi? = null,
    val deletion: DayDeletionUi? = null,
    val movingId: Long? = null,
    val addedFromWorkout: Int? = null,
    val isFinished: Boolean = false,
    val date: LocalDate? = null,
    val selection: DaySelectionUi? = null,
    val supersets: DaySupersetUi = DaySupersetUi(),
    val logWarning: Int? = null,
    val openLog: Boolean = false,
)

/**
 * Shows one routine day and changes it: adds exercises (from the picker, or every exercise of a logged workout with
 * its sets as predefined sets), reorders, moves and removes them, groups them into supersets (RTN-03), renames and
 * deletes the day, and opens "Log all" (RTN-03), first asking when the selected day already has some of the day's
 * exercises. Every change is stored at once; changes to the list run one at a time. Open dialogs and the selection
 * are kept in the [SavedStateHandle], so they survive rotation and the app being killed.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = RoutineDayViewModel.Factory::class)
class RoutineDayViewModel
    @AssistedInject
    constructor(
        @Assisted private val key: RoutineDayKey,
        private val days: RoutineDayRepository,
        private val dayExercises: RoutineExerciseRepository,
        predefinedSets: PredefinedSetRepository,
        exercises: ExerciseRepository,
        categories: CategoryRepository,
        private val saveDay: SaveRoutineDayUseCase,
        private val addWorkout: AddWorkoutToRoutineDayUseCase,
        private val workouts: WorkoutRepository,
        routineSupersets: RoutineSupersetRepository,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private val renameDraft = DayDraftHolder(savedState)
        private var writing: Job? = null
        private val ordering = Mutex()
        private val date: LocalDate = LocalDate.parse(key.date)

        private val day = days.observeDay(key.dayId)
        private val daySupersets = routineSupersets.observeDaySupersets(key.dayId)
        private val selected = savedState.getStateFlow(KEY_SELECTED, LongArray(0))

        /** The superset dialogs (RTN-03). */
        internal val supersets =
            RoutineDaySupersets(
                savedState,
                routineSupersets,
                RoutineDaySupersetHost(
                    dayId = key.dayId,
                    order = { dayExercises.observeDayExercises(key.dayId).first().map { it.id } },
                    launch = ::changeList,
                    closeSelection = ::onCloseSelection,
                    refused = { savedState[KEY_SUPERSET_REFUSED] = true },
                ),
            )

        private val rows: Flow<List<DayExerciseRow>> =
            combine(
                dayExercises.observeDayExercises(key.dayId),
                exercises.observeExercises(),
                categories.observeCategories(),
                predefinedSets.observeDayPredefinedSets(key.dayId),
                combine(daySupersets, selected, ::Pair),
            ) { entries, all, categories, sets, (supersetList, selectedIds) ->
                val byId = all.associateBy { it.id }
                val categoriesById = categories.associateBy { it.id }
                val setCounts = sets.groupingBy { it.routineExerciseId }.eachCount()
                entries.mapNotNull { entry ->
                    val exercise = byId[entry.exerciseId] ?: return@mapNotNull null
                    val category = categoriesById[exercise.categoryId]
                    DayExerciseRow(
                        id = entry.id,
                        exerciseId = exercise.id,
                        name = exercise.name,
                        categoryName = category?.name.orEmpty(),
                        categoryColor = category?.color ?: 0,
                        setCount = setCounts[entry.id] ?: 0,
                        superset = RoutineSupersetRules.supersetOf(supersetList, entry.id)?.label(),
                        isSelected = entry.id in selectedIds,
                    )
                }
            }

        private val routineDays: Flow<List<RoutineDayRow>> =
            day.flatMapLatest { day ->
                if (day == null) {
                    flowOf(emptyList())
                } else {
                    days.observeDays(day.routineId).map { list ->
                        list.map { RoutineDayRow(it.day.id, it.day.name, it.exerciseCount) }
                    }
                }
            }

        private data class Dialogs(
            val renameDraft: DayDraftUi?,
            val deletion: DayDeletionUi?,
            val movingId: Long?,
            val addedFromWorkout: Int?,
            val finished: Boolean,
        )

        private data class LogDialogs(
            val warning: Int?,
            val open: Boolean,
            val supersetRefused: Boolean,
        )

        private val logDialogs: Flow<LogDialogs> =
            combine(
                savedState.getStateFlow<Int?>(KEY_LOG_WARNING, null),
                savedState.getStateFlow(KEY_OPEN_LOG, false),
                savedState.getStateFlow(KEY_SUPERSET_REFUSED, false),
                ::LogDialogs,
            )

        private val supersetState: Flow<Pair<List<RoutineSuperset>, LogDialogs>> =
            combine(daySupersets, logDialogs, supersets.revision) { list, log, _ -> list to log }

        private val dialogs: Flow<Dialogs> =
            combine(
                renameDraft.ui,
                combine(
                    savedState.getStateFlow<Int?>(KEY_DELETION, null),
                    savedState.getStateFlow(KEY_DELETION_CHANGED, false),
                ) { count, changed -> count?.let { DayDeletionUi(it, changed) } },
                savedState.getStateFlow<Long?>(KEY_MOVING, null),
                savedState.getStateFlow<Int?>(KEY_ADDED, null),
                savedState.getStateFlow(KEY_FINISHED, false),
                ::Dialogs,
            )

        val uiState: StateFlow<RoutineDayUiState> =
            combine(day, rows, routineDays, dialogs, supersetState) { day, rows, routineDays, dialogs, superset ->
                val (supersetList, log) = superset
                val names = rows.associate { it.id to it.name }
                val selectedRows = rows.filter { it.isSelected }
                RoutineDayUiState(
                    isLoading = false,
                    name = day?.name.orEmpty(),
                    exercises = rows,
                    otherDays = routineDays.filter { it.id != key.dayId },
                    renameDraft = dialogs.renameDraft,
                    deletion = dialogs.deletion,
                    // Only while that exercise is still in this day.
                    movingId = dialogs.movingId?.takeIf { id -> rows.any { it.id == id } },
                    addedFromWorkout = dialogs.addedFromWorkout,
                    // A day deleted elsewhere (with its routine, or a stale back stack) has nothing to show.
                    isFinished = dialogs.finished || day == null,
                    date = date,
                    selection =
                        selectedRows.takeIf { it.isNotEmpty() }?.let { list ->
                            val ids = list.map { it.id }
                            val action = RoutineSupersetRules.selection(ids, rows.map { it.id }, supersetList)
                            DaySelectionUi(list.size, action)
                        },
                    supersets =
                        DaySupersetUi(
                            create = supersets.creation.ui(supersetList),
                            editor = supersets.editor.ui(supersetList, names),
                            refused = log.supersetRefused,
                        ),
                    logWarning = log.warning,
                    openLog = log.open,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RoutineDayUiState())

        /** Adds the exercise chosen in the picker at the end of the day. */
        fun onExercisePicked(exerciseId: Long) {
            changeList { dayExercises.addExercisesToDay(key.dayId, listOf(exerciseId)) }
        }

        /** Adds the exercises logged on [date] at the end of the day, in workout order, each once. */
        fun onWorkoutPicked(date: LocalDate) {
            changeList {
                when (val result = addWorkout(key.dayId, date)) {
                    is AddWorkoutResult.Added -> savedState[KEY_ADDED] = result.count
                    AddWorkoutResult.DayNotFound -> savedState[KEY_FINISHED] = true
                }
            }
        }

        fun onNoticeShown() {
            savedState[KEY_ADDED] = null
        }

        /** A long press: starts selection mode with the routine exercise [id], or adds it to the selection. */
        fun onLongClick(id: Long) {
            val ids = selected.value
            if (id !in ids) savedState[KEY_SELECTED] = ids + id
        }

        /** A tap in selection mode: selects or deselects [id]; nothing selected ends selection mode. */
        fun onToggleSelected(id: Long) {
            val ids = selected.value
            savedState[KEY_SELECTED] = if (id in ids) ids.filter { it != id }.toLongArray() else ids + id
        }

        fun onCloseSelection() {
            savedState[KEY_SELECTED] = LongArray(0)
        }

        /** "Superset" or "Add to superset" with the selected exercises, in the order they were selected. */
        fun onSupersetClick() {
            val shown = uiState.value.exercises.map { it.id }
            supersets.creation.onClick(selected.value.filter { it in shown })
        }

        fun onSupersetRefusedShown() {
            savedState[KEY_SUPERSET_REFUSED] = false
        }

        /**
         * "Log all": opens the review, or first asks whether to go on when the selected day already has some of the
         * day's exercises ([RoutineLogRules.alreadyLogged]).
         */
        fun onLogAllClick() {
            write {
                val exerciseIds = dayExercises.observeDayExercises(key.dayId).first().map { it.exerciseId }
                val logged = RoutineLogRules.alreadyLogged(exerciseIds, workouts.observeSetsOn(date).first())
                if (logged > 0) savedState[KEY_LOG_WARNING] = logged else savedState[KEY_OPEN_LOG] = true
            }
        }

        /** "Log anyway": the review opens although the day already has some of the exercises. */
        fun onConfirmLog() {
            if (savedState.get<Int>(KEY_LOG_WARNING) == null) return
            savedState[KEY_LOG_WARNING] = null
            savedState[KEY_OPEN_LOG] = true
        }

        fun onDismissLogWarning() {
            savedState[KEY_LOG_WARNING] = null
        }

        /** The screen opened the review. */
        fun onLogOpened() {
            savedState[KEY_OPEN_LOG] = false
        }

        /** Stores the exercises in the order [ids] (a drop), as one write. */
        fun onReorder(ids: List<Long>) {
            changeList { dayExercises.reorderDayExercises(key.dayId, ids) }
        }

        /** Moves the exercise [id] [by] places (negative is up), for TalkBack's move actions. */
        fun onMove(
            id: Long,
            by: Int,
        ) {
            changeList {
                val ids = dayExercises.observeDayExercises(key.dayId).first().map { it.id }
                val from = ids.indexOf(id)
                val moved = ListOrdering.move(ids, from, from + by)
                if (moved != ids) dayExercises.reorderDayExercises(key.dayId, moved)
            }
        }

        fun onRemove(id: Long) {
            changeList { dayExercises.removeExerciseFromDay(id) }
        }

        /** Asks for the day to move the exercise [id] to. */
        fun onMoveClick(id: Long) {
            savedState[KEY_MOVING] = id
        }

        fun onDismissMove() {
            savedState[KEY_MOVING] = null
        }

        /** Moves the exercise being moved to the end of the day [dayId] of the same routine. */
        fun onMoveTo(dayId: Long) {
            val id = savedState.get<Long>(KEY_MOVING) ?: return
            onDismissMove()
            changeList { dayExercises.moveExerciseToDay(id, dayId) }
        }

        fun onRenameClick() {
            write {
                val day = days.observeDay(key.dayId).first() ?: return@write
                if (renameDraft.name == null) renameDraft.open(day.name)
            }
        }

        fun onRenameChange(name: String) = renameDraft.onNameChange(name)

        fun onDismissRename() = renameDraft.close()

        fun onSaveRename() {
            val name = renameDraft.name ?: return
            write {
                // Renaming needs only the day's id; the routine's is passed along for the use case.
                val routineId = days.observeDay(key.dayId).first()?.routineId ?: 0L
                when (saveDay(routineId, key.dayId, name)) {
                    is SaveRoutineDayResult.Saved, SaveRoutineDayResult.NotFound -> renameDraft.close()
                    SaveRoutineDayResult.EmptyName -> renameDraft.markEdited()
                }
            }
        }

        /** Counts the day's exercises and opens the delete confirmation with that number. */
        fun onDeleteClick() {
            write {
                val count = days.getDayExerciseCount(key.dayId)
                if (count == null) savedState[KEY_FINISHED] = true else showDeletion(count, countsChanged = false)
            }
        }

        /** Deletes the day if it still has the number of exercises shown; otherwise shows the new number. */
        fun onConfirmDelete() {
            val shown = savedState.get<Int>(KEY_DELETION) ?: return
            write {
                when (val result = days.deleteDay(key.dayId, shown)) {
                    is RoutineDayDeletion.Deleted, RoutineDayDeletion.NotFound -> {
                        onDismissDelete()
                        savedState[KEY_FINISHED] = true
                    }

                    is RoutineDayDeletion.Changed -> {
                        showDeletion(result.exerciseCount, countsChanged = true)
                    }
                }
            }
        }

        fun onDismissDelete() {
            savedState[KEY_DELETION] = null
            savedState[KEY_DELETION_CHANGED] = false
        }

        private fun showDeletion(
            count: Int,
            countsChanged: Boolean,
        ) {
            savedState[KEY_DELETION_CHANGED] = countsChanged
            savedState[KEY_DELETION] = count
        }

        /** Changes the list of exercises; one change at a time, in the order asked. */
        private fun changeList(block: suspend () -> Unit) {
            if (savedState.get<Boolean>(KEY_FINISHED) == true) return
            viewModelScope.launch { ordering.withLock { block() } }
        }

        /** Runs one dialog write at a time and none after finishing, so a double tap cannot act twice. */
        private fun write(block: suspend () -> Unit) {
            if (writing?.isActive == true || savedState.get<Boolean>(KEY_FINISHED) == true) return
            writing = viewModelScope.launch { block() }
        }

        @AssistedFactory
        interface Factory {
            fun create(key: RoutineDayKey): RoutineDayViewModel
        }

        private companion object {
            const val KEY_DELETION = "deletion"
            const val KEY_DELETION_CHANGED = "deletionChanged"
            const val KEY_MOVING = "moving"
            const val KEY_ADDED = "addedFromWorkout"
            const val KEY_FINISHED = "finished"
            const val KEY_SELECTED = "selected"
            const val KEY_SUPERSET_REFUSED = "supersetRefused"
            const val KEY_LOG_WARNING = "logWarning"
            const val KEY_OPEN_LOG = "openLog"
        }
    }
