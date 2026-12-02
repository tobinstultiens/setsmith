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
import io.github.tobinstultiens.setsmith.core.domain.calc.RelativeDay
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCompletion
import io.github.tobinstultiens.setsmith.core.domain.calc.SetSelection
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.HomeDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.navigation.HomeKey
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
import java.time.LocalDate
import java.time.format.DateTimeParseException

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
            }
        }

        // The selected day lives in the saved state, so it survives the process being killed in the background;
        // a cold start has none and opens today.
        private val selectedDate: Flow<LocalDate> =
            savedStateHandle.getStateFlow(SELECTED_DATE, currentDate().toString()).map { parseDate(it, currentDate()) }

        // Bumped when the screen comes back to the foreground, which restarts the midnight timer below.
        private val foregrounds = MutableStateFlow(0)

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

        private fun stateFor(date: LocalDate) =
            combine(
                combine(
                    workouts.observeSetsOn(date),
                    exercises.observeExercises(),
                    categories.observeCategories(),
                    ::Triple,
                ),
                combine(
                    settings.homeDisplayOptions,
                    settings.unitSystem,
                    combine(settings.themeMode, settings.markSetsComplete, ::Pair),
                    ::Triple,
                ),
                today,
                combine(
                    workouts.observeWorkoutComment(date),
                    savedStateHandle.getStateFlow(COMMENT_DIALOG_OPEN, false),
                    savedStateHandle.getStateFlow(COMMENT_DRAFT, ""),
                    ::CommentState,
                ),
            ) { (sets, allExercises, allCategories), (options, unitSystem, themeAndProgress), today, comment ->
                val (themeMode, markSetsComplete) = themeAndProgress
                HomeUiState(
                    date = date,
                    relativeDay = RelativeDay.of(date, today),
                    isLoading = false,
                    exercises = exerciseList(sets, allExercises, allCategories, options, unitSystem),
                    unitSystem = unitSystem,
                    themeMode = themeMode,
                    showProgress = markSetsComplete,
                    workoutComment = comment.stored?.text,
                    commentDialog =
                        if (comment.isDialogOpen) {
                            WorkoutCommentDialogUi(text = comment.draft, canDelete = comment.stored != null)
                        } else {
                            null
                        },
                )
            }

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

        /** Shows the workout of [date]. */
        fun selectDate(date: LocalDate) {
            savedStateHandle[SELECTED_DATE] = date.toString()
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
                val workoutDates = if (skipEmptyDays) workouts.getWorkoutDates() else emptySet()
                selectDate(DayNavigation.move(currentSelection(), direction, skipEmptyDays, workoutDates))
            }
        }

        private fun currentSelection(): LocalDate = parseDate(savedStateHandle[SELECTED_DATE] ?: "", currentDate())

        /**
         * Switches to the next theme choice: follow system, light, dark, and around again.
         * A stand-in until the settings screen (SET-01) offers the choice.
         */
        fun onThemeClick() {
            val modes = ThemeMode.entries
            val next = modes[(modes.indexOf(uiState.value.themeMode) + 1) % modes.size]
            viewModelScope.launch { settings.setThemeMode(next) }
        }

        private companion object {
            const val SELECTED_DATE = "selected_date"
            const val APPLIED_REQUEST = "applied_open_request"
            const val COMMENT_DIALOG_OPEN = "comment_dialog_open"
            const val COMMENT_DRAFT = "comment_draft"
        }
    }

private data class CommentState(
    val stored: WorkoutComment?,
    val isDialogOpen: Boolean,
    val draft: String,
)

/** Groups the day's sets (already in workout order) per exercise; an exercise without sets does not appear. */
private fun exerciseList(
    sets: List<WorkoutSet>,
    allExercises: List<Exercise>,
    allCategories: List<Category>,
    options: HomeDisplayOptions,
    appSystem: UnitSystem,
): List<HomeExerciseUi> {
    val exercisesById = allExercises.associateBy { it.id }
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
