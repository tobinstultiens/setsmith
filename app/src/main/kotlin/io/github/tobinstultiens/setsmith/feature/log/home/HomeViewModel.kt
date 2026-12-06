package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.CommentText
import io.github.tobinstultiens.setsmith.core.domain.calc.DayDirection
import io.github.tobinstultiens.setsmith.core.domain.calc.DayNavigation
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseReplacement
import io.github.tobinstultiens.setsmith.core.domain.calc.PlannedSets
import io.github.tobinstultiens.setsmith.core.domain.calc.RelativeDay
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCompletion
import io.github.tobinstultiens.setsmith.core.domain.calc.SetSelection
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseRemoval
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.HomeDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteExercisesFromWorkoutUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReplaceExerciseInWorkoutUseCase
import io.github.tobinstultiens.setsmith.navigation.HomeKey
import io.github.tobinstultiens.setsmith.shared.SupersetLabel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Drives the home screen: the selected day and its workout, copying, moving and sharing it (LOG-08, in
 * [HomeTransfers]), its supersets (LOG-11, in [HomeSupersets]) and its workout timer (LOG-10, in [HomeTimer]). A long press on an exercise starts selection mode (LOG-07)
 * with Reorder, Replace and Delete for the selected exercises; the selection, the open reorder list and the open
 * delete question with the counts it states are kept in [SavedStateHandle], so they survive rotation and the app
 * being killed. Changing the day or leaving selection mode clears them.
 */
@HiltViewModel(assistedFactory = HomeViewModel.Factory::class)
class HomeViewModel
    @AssistedInject
    constructor(
        private val savedStateHandle: SavedStateHandle,
        private val currentDate: CurrentDate,
        private val settings: SettingsRepository,
        private val workouts: WorkoutRepository,
        private val exercises: ExerciseRepository,
        private val categories: CategoryRepository,
        private val replaceExercise: ReplaceExerciseInWorkoutUseCase,
        private val deleteExercises: DeleteExercisesFromWorkoutUseCase,
        transfers: HomeWorkoutTransfers,
        // The key the home screen was opened with; it may carry the date to start on (the calendar's "Go to day").
        @Assisted key: HomeKey = HomeKey(),
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(key: HomeKey): HomeViewModel
        }

        init {
            // A date in the key is applied once per request, before the first state is built, so the first frame
            // already shows it. The request is kept in the saved state, so a rotation or a restored process does
            // not move the user back from the day they navigated to.
            if (key.date != null && savedStateHandle.get<Int>(APPLIED_REQUEST) != key.request) {
                savedStateHandle[APPLIED_REQUEST] = key.request
                savedStateHandle[SELECTED_DATE] = parseDate(key.date, currentDate()).toString()
                savedStateHandle[OPENED_ON_TODAY] = currentSelection() == currentDate()
                // The training screen's "Add to superset": selection mode, with the exercise it was opened for.
                key.selectExerciseId?.let { savedStateHandle[SELECTED_EXERCISES] = longArrayOf(it) }
            }
        }

        // The selected day lives in the saved state, so it survives the process being killed in the background;
        // a cold start has none and opens today.
        private val selectedDate: Flow<LocalDate> =
            savedStateHandle.getStateFlow(SELECTED_DATE, currentDate().toString()).map { parseDate(it, currentDate()) }

        // Bumped when the screen comes back to the foreground, which restarts the midnight timer below.
        private val foregrounds = MutableStateFlow(0)

        // Selection mode: the selected exercises in the order they were selected; empty when not selecting.
        private val selectedIds = savedStateHandle.getStateFlow(SELECTED_EXERCISES, LongArray(0))
        private val isReordering = savedStateHandle.getStateFlow(REORDERING, false)

        // The open delete question: what it states (exercises, sets, comments), and whether that changed meanwhile.
        private val deletion = savedStateHandle.getStateFlow<IntArray?>(DELETION, null)
        private val deletionChanged = savedStateHandle.getStateFlow(DELETION_CHANGED, false)

        // One write to the day's order or exercises at a time, each against what is stored when it runs.
        private val workoutWrites = Mutex()

        /** Supersets (LOG-11): creating one from the selection, its editor and "Copy superset". */
        internal val supersets =
            HomeSupersets(
                savedState = savedStateHandle,
                tools = transfers.supersets,
                workouts = workouts,
                host = HomeSupersetHost(::currentSelection, ::write, ::onCloseSelection),
            )

        /** The workout timer of the selected day (LOG-10). */
        internal val timer =
            HomeTimer(
                savedState = savedStateHandle,
                tools = transfers.timer,
                settings = settings,
                host = HomeTimerHost(::currentSelection, ::selectDate, ::write),
            ).also { timer ->
                savedStateHandle.get<Boolean>(OPENED_ON_TODAY)?.let(timer::onDaySelected)
                savedStateHandle[OPENED_ON_TODAY] = null
            }

        // "Remove planned sets" (EFF-06).
        private val planned =
            HomePlanned(
                savedState = savedStateHandle,
                workouts = workouts,
                remove = transfers.removePlanned,
                host = HomeTransferHost(::currentSelection, ::selectDate, ::write),
            )

        // Copy, move and share (LOG-08).
        private val transfer =
            HomeTransfers(
                savedState = savedStateHandle,
                transfers = transfers,
                workouts = workouts,
                host = HomeTransferHost(::currentSelection, ::selectDate, ::write),
            )

        /**
         * Today's date according to the clock. It is read again at every midnight (the timer may oversleep while
         * the device is idle, hence also on every return to the foreground), so "Today" is right on a screen
         * that stays open. Only the label changes: the selected day is not moved.
         */
        @OptIn(ExperimentalCoroutinesApi::class)
        private val today: Flow<LocalDate> =
            foregrounds
                .flatMapLatest {
                    flow {
                        while (true) {
                            emit(currentDate())
                            delay(currentDate.untilTomorrow().toMillis() + 1)
                        }
                    }
                }.distinctUntilChanged()

        @OptIn(ExperimentalCoroutinesApi::class)
        val uiState: StateFlow<HomeUiState> =
            selectedDate
                .flatMapLatest { date -> stateFor(date) }
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(5_000),
                    HomeUiState(
                        date = currentSelection(),
                        relativeDay = RelativeDay.of(currentSelection(), currentDate()),
                    ),
                )

        private fun stateFor(date: LocalDate): Flow<HomeUiState> {
            val daySupersets = supersets.supersetsOn(date)
            return combine(
                combine(
                    workouts.observeSetsOn(date),
                    exercises.observeExercises(),
                    categories.observeCategories(),
                    ::Triple,
                ),
                combine(
                    settings.homeDisplayOptions,
                    settings.unitSystem,
                    combine(settings.confirmBeforeExit, settings.markSetsComplete, settings.trackEffort, ::DaySwitches),
                    ::Triple,
                ),
                timer.state(date, today),
                combine(
                    commentState(date),
                    combine(selectedIds, isReordering, deletion, deletionChanged, ::SelectionState),
                    planned.question,
                    ::Triple,
                ),
                combine(
                    transfer.state(date),
                    daySupersets,
                    supersets.state(date, daySupersets, exercises.observeExercises()),
                    ::Triple,
                ),
            ) {
                (sets, allExercises, allCategories),
                (options, unitSystem, switches),
                timerState,
                (comment, selecting, removePlanned),
                (transferState, supersetList, supersetState),
                ->
                val dayExercises = exerciseList(sets, allExercises, allCategories, options, unitSystem, supersetList)
                // Exercises that left the day (deleted, replaced elsewhere) leave the selection too.
                val selected = selecting.ids.filter { id -> dayExercises.any { it.exerciseId == id } }
                HomeUiState(
                    date = date,
                    relativeDay = RelativeDay.of(date, timerState.today),
                    isLoading = false,
                    exercises = dayExercises.map { it.copy(isSelected = it.exerciseId in selected) },
                    selection = selectionUi(selecting, selected, allExercises, dayExercises, supersetList),
                    unitSystem = unitSystem,
                    confirmBeforeExit = switches.confirmBeforeExit,
                    showProgress = switches.markSetsComplete,
                    showEffort = switches.trackEffort,
                    workoutComment = comment.stored?.text,
                    commentDialog = comment.dialog(),
                    transfer = transferState,
                    supersets = supersetState,
                    timer = timerState,
                    plannedCount = PlannedSets.plannedCount(sets),
                    removePlanned = removePlanned,
                )
            }
        }

        /** The stored comment of [date] with the comment dialog's state. */
        private fun commentState(date: LocalDate): Flow<CommentState> =
            combine(
                workouts.observeWorkoutComment(date),
                savedStateHandle.getStateFlow(COMMENT_DIALOG_OPEN, false),
                savedStateHandle.getStateFlow(COMMENT_DRAFT, ""),
                ::CommentState,
            )

        /** Opens the dialog for the comment of the selected day, filled with the stored comment, if any. */
        fun onCommentWorkoutClick() {
            val date = currentSelection()
            viewModelScope.launch {
                savedStateHandle[COMMENT_DRAFT] =
                    workouts
                        .observeWorkoutComment(date)
                        .first()
                        ?.text
                        .orEmpty()
                savedStateHandle[COMMENT_DIALOG_OPEN] = true
            }
        }

        /** The text in the comment field changed to [text]. */
        fun onCommentChange(text: String) {
            savedStateHandle[COMMENT_DRAFT] = CommentText.limit(text)
        }

        /** Stores [text] as the comment of the selected day; a blank text removes the comment. */
        fun onCommentSave(text: String) {
            val date = currentSelection()
            closeCommentDialog()
            val normalized = CommentText.normalize(text)
            viewModelScope.launch {
                if (normalized == null) {
                    workouts.deleteWorkoutComment(date)
                } else {
                    workouts.saveWorkoutComment(WorkoutComment(date, normalized))
                }
            }
        }

        /** Removes the comment of the selected day. */
        fun onCommentDelete() {
            val date = currentSelection()
            closeCommentDialog()
            viewModelScope.launch { workouts.deleteWorkoutComment(date) }
        }

        fun onCommentDismiss() = closeCommentDialog()

        private fun closeCommentDialog() {
            savedStateHandle[COMMENT_DIALOG_OPEN] = false
            savedStateHandle[COMMENT_DRAFT] = ""
        }

        /**
         * Shows the workout of [date]. Selection mode ends, and so do the timer's dialog and question: they belong to
         * the day they were opened on.
         */
        fun selectDate(date: LocalDate) {
            if (date.toString() != savedStateHandle.get<String>(SELECTED_DATE)) {
                onCloseSelection()
                supersets.closeAll()
                timer.closeAll()
                planned.close()
            }
            timer.onDaySelected(date == currentDate())
            savedStateHandle[SELECTED_DATE] = date.toString()
        }

        /** A long press on the exercise [id]: starts selection mode with it, or adds it to the selection. */
        fun onExerciseLongClick(id: Long) {
            val ids = selectedIds.value
            if (id !in ids) savedStateHandle[SELECTED_EXERCISES] = ids + id
        }

        /** A tap on the exercise [id] in selection mode: selects it, or deselects it (the last one ends the mode). */
        fun onExerciseSelectionToggle(id: Long) {
            val ids = selectedIds.value
            savedStateHandle[SELECTED_EXERCISES] = if (id in ids) ids.filter { it != id }.toLongArray() else ids + id
            if (selectedIds.value.isEmpty()) onCloseSelection()
        }

        /** Leaves selection mode (the close button, back): nothing is changed. */
        fun onCloseSelection() {
            savedStateHandle[SELECTED_EXERCISES] = LongArray(0)
            savedStateHandle[REORDERING] = false
            savedStateHandle[DELETION] = null
            savedStateHandle[DELETION_CHANGED] = false
            savedStateHandle[REPLACING] = null
        }

        /** "Reorder": opens the list of the day's exercises to drag into a new order. */
        fun onReorderClick() {
            if (selectedIds.value.isNotEmpty()) savedStateHandle[REORDERING] = true
        }

        /** The reorder list was closed; the selection stays. */
        fun onReorderDone() {
            savedStateHandle[REORDERING] = false
        }

        /** The day's exercises were dropped in the order [exerciseIds]: stores it. */
        fun onExercisesReorder(exerciseIds: List<Long>) {
            val date = currentSelection()
            write { workouts.reorderExercises(date, exerciseIds) }
        }

        /**
         * Moves the exercise [id] one place up ([by] -1) or down (1) in the day's order (TalkBack's moves): a member
         * of a superset within it, another exercise past a whole superset ([SupersetOrder.moveExercise]).
         */
        fun onExerciseMove(
            id: Long,
            by: Int,
        ) = moveInDay { order, groups -> SupersetOrder.moveExercise(order, groups, id, by) }

        /** "Superset" or "Add to superset" in selection mode, with the selected exercises. */
        fun onSupersetClick() = supersets.creation.onClick(selectedIds.value.toList())

        /** Moves the whole superset of [memberId] one block up ([by] -1) or down (1) ([SupersetOrder.moveGroup]). */
        fun onSupersetMove(
            memberId: Long,
            by: Int,
        ) = moveInDay { order, groups -> SupersetOrder.moveGroup(order, groups, memberId, by) }

        private fun moveInDay(move: (order: List<Long>, groups: List<List<Long>>) -> List<Long>?) {
            val date = currentSelection()
            write {
                val order = WorkoutOrder.exerciseIds(workouts.observeSetsOn(date).first())
                val groups = supersets.supersetsOn(date).first().map { it.exerciseIds }
                move(order, groups)?.let { workouts.reorderExercises(date, it) }
            }
        }

        /**
         * "Replace" with exactly one exercise selected: remembers it, so the exercise chosen in the picker (limited
         * to its type) replaces it in [onReplacementPicked], even after the app was killed in between.
         */
        fun onReplaceStarted(exerciseId: Long) {
            savedStateHandle[REPLACING] = exerciseId
        }

        /**
         * The exercise [replacementId] was chosen to replace the remembered one: the day's sets of the replaced
         * exercise move to it ([ReplaceExerciseInWorkoutUseCase]) and selection mode ends.
         */
        fun onReplacementPicked(replacementId: Long) {
            val replacedId = savedStateHandle.get<Long>(REPLACING) ?: return
            val date = currentSelection()
            onCloseSelection()
            write { replaceExercise(date, replacedId, replacementId) }
        }

        /** "Delete": counts what deleting the selected exercises from this day removes, and asks to confirm that. */
        fun onDeleteClick() {
            val ids = selectedIds.value.toList()
            if (ids.isEmpty()) return
            val date = currentSelection()
            viewModelScope.launch { askToDelete(deleteExercises.removal(date, ids), changed = false) }
        }

        private fun askToDelete(
            removal: WorkoutExerciseRemoval,
            changed: Boolean,
        ) {
            savedStateHandle[DELETION] = intArrayOf(removal.exerciseCount, removal.setCount, removal.commentCount)
            savedStateHandle[DELETION_CHANGED] = changed
        }

        /**
         * The delete was confirmed: removes the selected exercises' sets of this day if what that removes is still
         * what the question stated. If the day changed meanwhile nothing is removed and the question asks again
         * with the new counts.
         */
        fun onDeleteConfirm() {
            val counts = deletion.value ?: return
            val ids = selectedIds.value.toList()
            val date = currentSelection()
            val confirmed = WorkoutExerciseRemoval(counts[0], counts[1], counts[2])
            write {
                when (val result = deleteExercises(date, ids, confirmed)) {
                    is WorkoutExerciseDeletion.Deleted -> onCloseSelection()
                    is WorkoutExerciseDeletion.Changed -> askToDelete(result.current, changed = true)
                }
            }
        }

        /** The delete question was dismissed: nothing is deleted and the selection stays. */
        fun onDeleteDismiss() {
            savedStateHandle[DELETION] = null
            savedStateHandle[DELETION_CHANGED] = false
        }

        /** "Remove planned sets" in the menu: asks, naming how many the day has (EFF-06). */
        fun onRemovePlannedClick() = planned.onRemoveClick()

        /** The question was confirmed: the day's planned sets are deleted, nothing else. */
        fun onRemovePlannedConfirm() = planned.onRemoveConfirm()

        fun onRemovePlannedDismiss() = planned.close()

        /** The message of the last copy or move was shown. */
        fun onTransferMessageShown() = transfer.onMessageShown()

        /** The day [source] was picked to copy from; the copy screen opens for it if it has sets. */
        fun onCopySourcePicked(source: LocalDate) = transfer.onCopySourcePicked(source)

        /** The copy screen asked for by the state was opened. */
        fun onCopyScreenOpened() = transfer.onCopyScreenOpened()

        /** "Copy previous workout": copies the latest earlier workout to the selected day. */
        fun onCopyPreviousClick() = transfer.onCopyPreviousClick()

        /** The day [to] was picked to move the selected day's whole workout to. */
        fun onMoveTargetPicked(to: LocalDate) = transfer.onMoveRequested(currentSelection(), to, emptySet())

        /** The move review (GAP-02) asks to move the workout of [from] to [to], keeping the unticked sets [kept]. */
        fun onMoveRequested(
            from: LocalDate,
            to: LocalDate,
            kept: Set<Long>,
        ) = transfer.onMoveRequested(from, to, kept)

        fun onMoveConfirm() = transfer.onMoveConfirm()

        fun onMoveDismiss() = transfer.onMoveDismiss()

        private fun write(block: suspend () -> Unit) {
            viewModelScope.launch { workoutWrites.withLock { block() } }
        }

        /** Moves to the day before the selected one, or with "skip empty days" on to the nearest earlier workout day. */
        fun onPreviousDay() = move(DayDirection.BACKWARD)

        /** Moves to the day after the selected one, or with "skip empty days" on to the nearest later workout day. */
        fun onNextDay() = move(DayDirection.FORWARD)

        /** Returns to today, as the clock says now. */
        fun onTodayClick() = selectDate(currentDate())

        /** The screen came (back) to the foreground: check whether the day has changed meanwhile. */
        fun onScreenStarted() = foregrounds.update { it + 1 }

        private fun move(direction: DayDirection) {
            viewModelScope.launch {
                val skipEmptyDays = settings.skipEmptyDays.first()
                // A day with only planned sets (EFF-01) is not empty: it holds sets to do.
                val workoutDates = if (skipEmptyDays) workouts.getDatesWithSets() else emptySet()
                selectDate(DayNavigation.move(currentSelection(), direction, skipEmptyDays, workoutDates))
            }
        }

        private fun currentSelection(): LocalDate = parseDate(savedStateHandle[SELECTED_DATE] ?: "", currentDate())

        private companion object {
            const val SELECTED_DATE = "selected_date"
            const val APPLIED_REQUEST = "applied_open_request"
            const val OPENED_ON_TODAY = "opened_on_today"
            const val COMMENT_DIALOG_OPEN = "comment_dialog_open"
            const val COMMENT_DRAFT = "comment_draft"
            const val SELECTED_EXERCISES = "selected_exercises"
            const val REORDERING = "reordering_exercises"
            const val DELETION = "deletion_counts"
            const val DELETION_CHANGED = "deletion_changed"
            const val REPLACING = "replacing_exercise"
        }
    }

/** The selection mode part of the saved state. */
private class SelectionState(
    val ids: LongArray,
    val isReordering: Boolean,
    val deletion: IntArray?,
    val deletionChanged: Boolean,
) {
    /** What the screen shows of it, for the [selected] exercises still on the day; null when not selecting. */
    fun toUi(selected: List<Long>): HomeSelectionUi? =
        if (selected.isEmpty()) {
            null
        } else {
            HomeSelectionUi(
                exerciseIds = selected,
                isReordering = isReordering,
                deletion =
                    deletion?.let {
                        HomeDeletionUi(WorkoutExerciseRemoval(it[0], it[1], it[2]), hasChanged = deletionChanged)
                    },
            )
        }
}

/** The settings the home screen shows as they are: "Confirm before exit", "Mark sets complete" and "Track effort". */
private data class DaySwitches(
    val confirmBeforeExit: Boolean,
    val markSetsComplete: Boolean,
    val trackEffort: Boolean,
)

private data class CommentState(
    val stored: WorkoutComment?,
    val isDialogOpen: Boolean,
    val draft: String,
) {
    fun dialog(): WorkoutCommentDialogUi? =
        if (isDialogOpen) WorkoutCommentDialogUi(text = draft, canDelete = stored != null) else null
}

/**
 * Selection mode as the screen shows it, or null when it is off: Replace needs exactly one exercise (the picker
 * offers what the domain rule allows), and "Superset" does what [SupersetRules.selection] says, the rule the screen
 * states.
 */
private fun selectionUi(
    selecting: SelectionState,
    selected: List<Long>,
    allExercises: List<Exercise>,
    dayExercises: List<HomeExerciseUi>,
    supersets: List<Superset>,
): HomeSelectionUi? =
    selecting.toUi(selected)?.copy(
        replacement =
            selected
                .singleOrNull()
                ?.let { id -> allExercises.firstOrNull { it.id == id } }
                ?.let(ExerciseReplacement::candidates),
        supersetAction = SupersetRules.selection(selected, dayExercises.map { it.exerciseId }, supersets),
    )

/** Groups the day's sets (already in workout order) per exercise; an exercise without sets does not appear. */
private fun exerciseList(
    sets: List<WorkoutSet>,
    allExercises: List<Exercise>,
    allCategories: List<Category>,
    options: HomeDisplayOptions,
    appSystem: UnitSystem,
    supersets: List<Superset>,
): List<HomeExerciseUi> {
    val exercisesById = allExercises.associateBy { it.id }
    val supersetOf =
        supersets
            .flatMap { superset ->
                superset.exerciseIds.map { it to SupersetLabel.of(superset) }
            }.toMap()
    val categoriesById = allCategories.associateBy { it.id }
    return sets
        .groupBy { it.exerciseId }
        .mapNotNull { (exerciseId, exerciseSets) ->
            val exercise = exercisesById[exerciseId] ?: return@mapNotNull null
            val category = categoriesById[exercise.categoryId]
            HomeExerciseUi(
                exerciseId = exercise.id,
                name = exercise.name,
                type = exercise.type,
                categoryName = category?.name?.takeIf { options.showCategoryName },
                categoryColor = category?.color?.takeIf { options.showCategoryColor },
                sets = SetSelection.select(exerciseSets, options),
                progress = SetCompletion.progress(exerciseSets),
                weightUnits = WeightUnitRules.resolve(exercise.weightUnit, appSystem),
                superset = supersetOf[exercise.id],
            )
        }
}

// A value that cannot be read (it is only ever written by selectDate) falls back to today.
private fun parseDate(
    text: String,
    fallback: LocalDate,
): LocalDate =
    try {
        LocalDate.parse(text)
    } catch (_: DateTimeParseException) {
        fallback
    }
