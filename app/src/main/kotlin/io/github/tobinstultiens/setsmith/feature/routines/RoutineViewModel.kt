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
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineSupersetRules
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.DayContents
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineContents
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDayDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDeletion
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.PredefinedSetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineDayRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddWorkoutResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddWorkoutToRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopyRoutineResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopyRoutineUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CountLoggedRoutineExercisesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveRoutineContentsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineDayResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineUseCase
import io.github.tobinstultiens.setsmith.navigation.RoutinesKey
import io.github.tobinstultiens.setsmith.shared.PlanSettings
import io.github.tobinstultiens.setsmith.shared.exercisePlanOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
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
 * The routine screen (RTN-01): one routine with every day and its exercises, and everything that changes them. The
 * routine shown is the one chosen in the switcher, else the one shown last (stored in the settings), else the first.
 * Every change is stored at once; changes to the lists run one at a time. Edit mode, the chosen routine, the open
 * dialogs and the selection are kept in the [SavedStateHandle], so they survive rotation and the app being killed.
 * The dialogs are held by [RoutineDialogState], the superset dialogs by [RoutineDaySupersets].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = RoutineViewModel.Factory::class)
class RoutineViewModel
    @AssistedInject
    constructor(
        @Assisted private val key: RoutinesKey,
        private val routines: RoutineRepository,
        private val days: RoutineDayRepository,
        private val dayExercises: RoutineExerciseRepository,
        predefinedSets: PredefinedSetRepository,
        private val exercises: ExerciseRepository,
        private val categories: CategoryRepository,
        private val saveRoutine: SaveRoutineUseCase,
        private val saveDay: SaveRoutineDayUseCase,
        private val copyRoutine: CopyRoutineUseCase,
        private val addWorkout: AddWorkoutToRoutineDayUseCase,
        private val workouts: WorkoutRepository,
        routineSupersets: RoutineSupersetRepository,
        private val settings: SettingsRepository,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private val date: LocalDate = LocalDate.parse(key.date)
        private var writing: Job? = null
        private val ordering = Mutex()
        private val source = ObserveRoutineContentsUseCase(days, dayExercises, predefinedSets, routineSupersets)
        private val countLogged = CountLoggedRoutineExercisesUseCase(dayExercises, workouts)
        private val selected = savedState.getStateFlow(KEY_SELECTED, LongArray(0))

        /** The superset dialogs (RTN-03). */
        internal val supersets =
            RoutineDaySupersets(
                savedState,
                routineSupersets,
                RoutineDaySupersetHost(
                    order = { dayId -> dayExercises.observeDayExercises(dayId).first().map { it.id } },
                    launch = ::changeList,
                    closeSelection = ::onCloseSelection,
                    refused = { savedState[KEY_SUPERSET_REFUSED] = true },
                ),
            )

        private val routineList = routines.observeRoutines()

        /** The routine shown: the chosen one, else the one shown last (stored, so also after a restart; one deleted since is skipped), else the first; null when there is none. */
        private val shownId: Flow<Long?> =
            combine(
                routineList,
                savedState.getStateFlow<Long?>(KEY_ROUTINE, null),
                settings.lastRoutineId,
            ) { all, chosen, last ->
                val ids = all.map { it.routine.id }
                listOf(chosen, last).firstOrNull { it != null && it in ids } ?: ids.firstOrNull()
            }.distinctUntilChanged()

        private val dialogState =
            RoutineDialogState(savedState, routines, shownId) {
                uiState.value.days.associate { it.id to it.name }
            }

        private val contents: Flow<List<DayContents>> =
            shownId.flatMapLatest { id -> if (id == null) flowOf(emptyList()) else source(id) }

        private val catalog: Flow<Pair<Map<Long, Exercise>, Map<Long, Category>>> =
            combine(exercises.observeExercises(), categories.observeCategories()) { all, cats ->
                all.associateBy { it.id } to cats.associateBy { it.id }
            }

        private val planSettings: Flow<PlanSettings> =
            combine(settings.unitSystem, settings.trackEffort, ::PlanSettings)

        private val shown: Flow<RoutineShown> =
            combine(
                shownId,
                shownId.flatMapLatest { id -> if (id == null) flowOf(null) else routines.observeRoutine(id) },
                contents,
                catalog,
                planSettings,
            ) { id, routine, contents, (byId, categoriesById), plan ->
                RoutineShown(
                    id,
                    routine?.name.orEmpty(),
                    routine?.notes.orEmpty(),
                    blocks(contents, byId, categoriesById, plan),
                )
            }

        val uiState: StateFlow<RoutineUiState> =
            combine(
                routineList,
                shown,
                combine(dialogState.dialogs, selected, supersets.revision) { dialogs, ids, _ -> dialogs to ids },
                contents,
            ) { all, shown, (dialogs, ids), contents ->
                val rows =
                    shown.days.map { day ->
                        day.copy(
                            exercises =
                                day.exercises.map {
                                    it.copy(
                                        isSelected =
                                            it.id in ids,
                                    )
                                },
                        )
                    }
                val names = rows.flatMap { it.exercises }.associate { it.id to it.name }
                val allSupersets = contents.flatMap { it.supersets }
                RoutineUiState(
                    isLoading = false,
                    routines = all.map { RoutineChoice(it.routine.id, it.routine.name, it.routine.id == shown.id) },
                    routineId = shown.id,
                    name = shown.name,
                    notes = shown.notes,
                    days = rows,
                    isEditing = dialogs.isEditing,
                    date = date,
                    draft = dialogs.draft,
                    dayName = dialogs.dayName,
                    dayDeletion = dialogs.dayDeletion,
                    deletion = dialogs.deletion,
                    // Only while that exercise is still on the screen.
                    movingId = dialogs.movingId?.takeIf { id -> rows.any { day -> day.exercises.any { it.id == id } } },
                    copyingDayId = dialogs.copyingDayId?.takeIf { id -> rows.any { it.id == id } },
                    selection = selectionOf(rows, ids, contents),
                    supersets =
                        DaySupersetUi(
                            create =
                                supersets.creation.ui { dayId ->
                                    contents.firstOrNull { it.day.id == dayId }?.supersets.orEmpty()
                                },
                            editor = supersets.editor.ui(allSupersets, names),
                            refused = dialogs.supersetRefused,
                        ),
                    logWarning = dialogs.logWarning,
                    openLogDayId = dialogs.openLogDayId,
                    copyFailed = dialogs.copyFailed,
                    addedFromWorkout = dialogs.addedFromWorkout,
                    dayCopy = dialogs.dayCopy,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), RoutineUiState())

        init {
            // The entry opens the routine shown last again.
            viewModelScope.launch { shownId.collect { if (it != null) settings.setLastRoutineId(it) } }
        }

        private fun blocks(
            contents: List<DayContents>,
            byId: Map<Long, Exercise>,
            categoriesById: Map<Long, Category>,
            plan: PlanSettings,
        ): List<DayBlock> =
            contents.map { day ->
                DayBlock(
                    id = day.day.id,
                    name = day.day.name,
                    exercises =
                        day.exercises.mapNotNull { entry ->
                            val exercise = byId[entry.exerciseId] ?: return@mapNotNull null
                            val category = categoriesById[exercise.categoryId]
                            DayExerciseRow(
                                id = entry.id,
                                exerciseId = exercise.id,
                                name = exercise.name,
                                categoryName = category?.name.orEmpty(),
                                categoryColor = category?.color ?: 0,
                                setCount = day.setCounts[entry.id] ?: 0,
                                superset = RoutineSupersetRules.supersetOf(day.supersets, entry.id)?.label(),
                                plan = exercisePlanOf(exercise, day.sets[entry.id].orEmpty(), plan),
                            )
                        },
                )
            }

        private fun selectionOf(
            rows: List<DayBlock>,
            ids: LongArray,
            contents: List<DayContents>,
        ): DaySelectionUi? {
            val day = rows.firstOrNull { block -> block.exercises.any { it.id in ids } } ?: return null
            val chosen = day.exercises.filter { it.id in ids }
            val supersetList = contents.firstOrNull { it.day.id == day.id }?.supersets.orEmpty()
            val action = RoutineSupersetRules.selection(chosen.map { it.id }, day.exercises.map { it.id }, supersetList)
            return DaySelectionUi(day.id, chosen.size, action)
        }

        // The routine and edit mode.

        fun onSelectRoutine(id: Long) {
            savedState[KEY_ROUTINE] = id
            onCloseSelection()
        }

        /** Enters or leaves edit mode; leaving it ends selection mode. */
        fun onEditingChange(editing: Boolean) {
            savedState[KEY_EDITING] = editing
            if (!editing) onCloseSelection()
        }

        fun onNewRoutineClick() = dialogState.openNew()

        fun onEditNameClick() {
            write {
                val id = shownId.first() ?: return@write
                val routine = routines.observeRoutine(id).first() ?: return@write
                dialogState.openEdit(routine.name, routine.notes)
            }
        }

        fun onNameChange(name: String) = dialogState.activeDraft().onNameChange(name)

        fun onNotesChange(notes: String) = dialogState.activeDraft().onNotesChange(notes)

        fun onDismissDraft() = dialogState.activeDraft().close()

        /** Stores the new routine and shows it, or the name and notes of the routine; a name not accepted is the field's error. */
        fun onSaveDraft() {
            val isNew = dialogState.newDraft.isOpen
            val draft = dialogState.activeDraft()
            val name = draft.name ?: return
            val notes = draft.notes
            write {
                val id = if (isNew) SaveRoutineUseCase.NEW_ROUTINE else shownId.first() ?: return@write
                when (val result = saveRoutine(id, name, notes)) {
                    is SaveRoutineResult.Saved -> {
                        draft.close()
                        if (isNew) {
                            savedState[KEY_ROUTINE] = result.id
                            savedState[KEY_EDITING] = true
                        }
                    }

                    SaveRoutineResult.NotFound -> {
                        draft.close()
                    }

                    is SaveRoutineResult.InvalidName -> {
                        draft.markEdited()
                    }
                }
            }
        }

        /** Copies the routine with its days and exercises under a free name made by [naming], and shows the copy. */
        fun onCopy(naming: CopyNaming) {
            write {
                val id = shownId.first() ?: return@write
                when (val result = copyRoutine(id, naming)) {
                    is CopyRoutineResult.Copied -> savedState[KEY_ROUTINE] = result.id
                    CopyRoutineResult.NameTaken -> savedState[KEY_COPY_FAILED] = true
                    CopyRoutineResult.NotFound -> Unit
                }
            }
        }

        fun onCopyFailedShown() {
            savedState[KEY_COPY_FAILED] = false
        }

        /** Counts the routine's days and exercises and opens the delete confirmation with those numbers. */
        fun onDeleteClick() {
            write {
                val id = shownId.first() ?: return@write
                routines.getRoutineContents(id)?.let { showDeletion(it, countsChanged = false) }
            }
        }

        /**
         * Deletes the routine with exactly the days and exercises the confirmation showed. If they changed
         * meanwhile, nothing is deleted and the confirmation shows the new numbers instead. Another routine is
         * shown afterwards.
         */
        fun onConfirmDelete() {
            val shownCounts = savedState.get<IntArray>(KEY_DELETION)?.let { RoutineContents(it[0], it[1]) } ?: return
            write {
                val id = shownId.first() ?: return@write
                when (val result = routines.deleteRoutine(id, shownCounts)) {
                    is RoutineDeletion.Deleted, RoutineDeletion.NotFound -> {
                        onDismissDelete()
                        savedState[KEY_ROUTINE] = null
                        savedState[KEY_EDITING] = false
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
            counts: RoutineContents,
            countsChanged: Boolean,
        ) {
            savedState[KEY_DELETION_CHANGED] = countsChanged
            savedState[KEY_DELETION] = intArrayOf(counts.dayCount, counts.exerciseCount)
        }

        // The days.

        fun onAddDayClick() = dialogState.openDayName(dayId = null, name = "")

        fun onRenameDayClick(dayId: Long) {
            val name =
                uiState.value.days
                    .firstOrNull { it.id == dayId }
                    ?.name ?: return
            dialogState.openDayName(dayId, name)
        }

        fun onDayNameChange(name: String) = dialogState.dayDraft.onNameChange(name)

        fun onDismissDayName() = dialogState.closeDayName()

        /** Adds the day after the others or renames it; an empty name is shown as the field's error. */
        fun onSaveDayName() {
            val name = dialogState.dayDraft.name ?: return
            val target = dialogState.dayTarget
            write {
                val routineId = shownId.first() ?: return@write
                val result = saveDay(routineId, target ?: SaveRoutineDayUseCase.NEW_DAY, name)
                when (result) {
                    is SaveRoutineDayResult.Saved, SaveRoutineDayResult.NotFound -> dialogState.closeDayName()
                    SaveRoutineDayResult.EmptyName -> dialogState.dayDraft.markEdited()
                }
            }
        }

        /** Stores the days in the order [ids] (a drop), as one write. */
        fun onReorderDays(ids: List<Long>) {
            changeList { shownId.first()?.let { days.reorderDays(it, ids) } }
        }

        /** Moves the day [id] [by] places (negative is up), for TalkBack's move actions. */
        fun onMoveDay(
            id: Long,
            by: Int,
        ) {
            changeList {
                val routineId = shownId.first() ?: return@changeList
                val ids = days.observeDays(routineId).first().map { it.day.id }
                val from = ids.indexOf(id)
                val moved = ListOrdering.move(ids, from, from + by)
                if (moved != ids) days.reorderDays(routineId, moved)
            }
        }

        /** Asks for the routine to copy the day [dayId] to; what came of the copy before is no longer shown. */
        fun onCopyDayClick(dayId: Long) {
            onDayCopyShown()
            savedState[KEY_COPYING_DAY] = dayId
        }

        fun onDismissCopyDay() {
            savedState[KEY_COPYING_DAY] = null
        }

        /** Copies the day asked about to the end of the routine [routineId]; the screen stays on its routine (RTN-04). */
        fun onCopyDayTo(routineId: Long) {
            val dayId = savedState.get<Long>(KEY_COPYING_DAY) ?: return
            val state = uiState.value
            val dayName = state.days.firstOrNull { it.id == dayId }?.name
            val routineName = state.otherRoutines.firstOrNull { it.id == routineId }?.name
            onDismissCopyDay()
            changeList {
                // A name is missing when the day or the routine has just been deleted.
                val names = if (dayName == null || routineName == null) null else arrayOf(dayName, routineName)
                val copied = names != null && days.copyDay(dayId, routineId) != null
                savedState[KEY_DAY_COPIED] = names.takeIf { copied }
                savedState[KEY_DAY_COPY_FAILED] = !copied
            }
        }

        fun onDayCopyShown() {
            savedState[KEY_DAY_COPIED] = null
            savedState[KEY_DAY_COPY_FAILED] = false
        }

        /** Counts the day's exercises and opens the delete confirmation with that number. */
        fun onDeleteDayClick(dayId: Long) {
            write {
                val count = days.getDayExerciseCount(dayId) ?: return@write
                showDayDeletion(dayId, count, countsChanged = false)
            }
        }

        /** Deletes the day if it still has the number of exercises shown; otherwise shows the new number. */
        fun onConfirmDeleteDay() {
            val dayId = savedState.get<Long>(KEY_DAY_DELETION_ID) ?: return
            val shownCount = savedState.get<Int>(KEY_DAY_DELETION) ?: return
            write {
                when (val result = days.deleteDay(dayId, shownCount)) {
                    is RoutineDayDeletion.Deleted, RoutineDayDeletion.NotFound -> onDismissDeleteDay()
                    is RoutineDayDeletion.Changed -> showDayDeletion(dayId, result.exerciseCount, countsChanged = true)
                }
            }
        }

        fun onDismissDeleteDay() {
            savedState[KEY_DAY_DELETION] = null
            savedState[KEY_DAY_DELETION_ID] = null
            savedState[KEY_DAY_DELETION_CHANGED] = false
        }

        private fun showDayDeletion(
            dayId: Long,
            count: Int,
            countsChanged: Boolean,
        ) {
            savedState[KEY_DAY_DELETION_CHANGED] = countsChanged
            savedState[KEY_DAY_DELETION_ID] = dayId
            savedState[KEY_DAY_DELETION] = count
        }

        // The exercises of the days.

        /** The day the next exercise or workout from a picker is added to: the picker opens after this. */
        fun onPickTarget(dayId: Long) {
            savedState[KEY_PICK_DAY] = dayId
        }

        /** Adds the exercise chosen in the picker at the end of the day it was opened for. */
        fun onExercisePicked(exerciseId: Long) {
            val dayId = savedState.get<Long>(KEY_PICK_DAY) ?: return
            changeList { dayExercises.addExercisesToDay(dayId, listOf(exerciseId)) }
        }

        /** Adds the exercises logged on [date] at the end of the day the calendar was opened for, in workout order. */
        fun onWorkoutPicked(date: LocalDate) {
            val dayId = savedState.get<Long>(KEY_PICK_DAY) ?: return
            changeList {
                val result = addWorkout(dayId, date)
                if (result is AddWorkoutResult.Added) savedState[KEY_ADDED] = result.count
            }
        }

        fun onNoticeShown() {
            savedState[KEY_ADDED] = null
        }

        /** Stores the exercises of the day [dayId] in the order [ids] (a drop), as one write. */
        fun onReorderExercises(
            dayId: Long,
            ids: List<Long>,
        ) {
            changeList { dayExercises.reorderDayExercises(dayId, ids) }
        }

        /** Moves the exercise [id] of the day [dayId] [by] places (negative is up), for TalkBack's move actions. */
        fun onMoveExercise(
            dayId: Long,
            id: Long,
            by: Int,
        ) {
            changeList {
                val ids = dayExercises.observeDayExercises(dayId).first().map { it.id }
                val from = ids.indexOf(id)
                val moved = ListOrdering.move(ids, from, from + by)
                if (moved != ids) dayExercises.reorderDayExercises(dayId, moved)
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

        // Selection and supersets.

        /** "Superset" in an exercise's menu: starts selection mode with the routine exercise [id]. */
        fun onSelectClick(id: Long) {
            savedState[KEY_SELECTED] = longArrayOf(id)
        }

        /** A tap in selection mode: selects or deselects [id] (of the selected day); nothing selected ends it. */
        fun onToggleSelected(id: Long) {
            val ids = selected.value
            val current = uiState.value
            val selectionDay = current.selection?.dayId
            val day = current.days.firstOrNull { block -> block.exercises.any { it.id == id } } ?: return
            if (selectionDay != null && selectionDay != day.id) return
            savedState[KEY_SELECTED] = if (id in ids) ids.filter { it != id }.toLongArray() else ids + id
        }

        fun onCloseSelection() {
            savedState[KEY_SELECTED] = LongArray(0)
        }

        /** "Superset" or "Add to superset" with the selected exercises, in the order they were selected. */
        fun onSupersetClick() {
            val selection = uiState.value.selection ?: return
            val day = uiState.value.days.firstOrNull { it.id == selection.dayId } ?: return
            val shown = day.exercises.map { it.id }
            supersets.creation.onClick(selection.dayId, selected.value.filter { it in shown })
        }

        fun onSupersetRefusedShown() {
            savedState[KEY_SUPERSET_REFUSED] = false
        }

        // Log all (RTN-03).

        /**
         * "Log all" of the day [dayId]: opens the review, or first asks whether to go on when the selected date
         * already has some of the day's exercises ([CountLoggedRoutineExercisesUseCase]).
         */
        fun onLogAllClick(dayId: Long) {
            write {
                val logged = countLogged(dayId, date)
                if (logged > 0) {
                    savedState[KEY_LOG_WARNING] = longArrayOf(dayId, logged.toLong())
                } else {
                    savedState[KEY_OPEN_LOG] = dayId
                }
            }
        }

        /** "Log anyway": the review opens although the date already has some of the exercises. */
        fun onConfirmLog() {
            val warning = savedState.get<LongArray>(KEY_LOG_WARNING) ?: return
            savedState[KEY_LOG_WARNING] = null
            savedState[KEY_OPEN_LOG] = warning[0]
        }

        fun onDismissLogWarning() {
            savedState[KEY_LOG_WARNING] = null
        }

        /** The screen opened the review. */
        fun onLogOpened() {
            savedState[KEY_OPEN_LOG] = null
        }

        /** Changes a list; one change at a time, in the order asked. */
        private fun changeList(block: suspend () -> Unit) {
            viewModelScope.launch { ordering.withLock { block() } }
        }

        /** Runs one dialog write at a time, so a double tap cannot save, copy or delete twice. */
        private fun write(block: suspend () -> Unit) {
            if (writing?.isActive == true) return
            writing = viewModelScope.launch { block() }
        }

        @AssistedFactory
        interface Factory {
            fun create(key: RoutinesKey): RoutineViewModel
        }

        internal companion object {
            const val STOP_TIMEOUT_MS = 5_000L
            const val KEY_ROUTINE = "routine"
            const val KEY_EDITING = "editing"
            const val KEY_DELETION = "deletion"
            const val KEY_DELETION_CHANGED = "deletionChanged"
            const val KEY_DAY_DELETION = "dayDeletion"
            const val KEY_DAY_DELETION_ID = "dayDeletionId"
            const val KEY_DAY_DELETION_CHANGED = "dayDeletionChanged"
            const val KEY_COPY_FAILED = "copyFailed"
            const val KEY_MOVING = "moving"
            const val KEY_COPYING_DAY = "copyingDay"
            const val KEY_DAY_COPIED = "dayCopied"
            const val KEY_DAY_COPY_FAILED = "dayCopyFailed"
            const val KEY_ADDED = "addedFromWorkout"
            const val KEY_PICK_DAY = "pickDay"
            const val KEY_SELECTED = "selected"
            const val KEY_SUPERSET_REFUSED = "supersetRefused"
            const val KEY_LOG_WARNING = "logWarning"
            const val KEY_OPEN_LOG = "openLog"
        }
    }

/** The routine shown with its days as blocks (before the selection and the dialogs are added). */
private data class RoutineShown(
    val id: Long?,
    val name: String,
    val notes: String,
    val days: List<DayBlock>,
)
