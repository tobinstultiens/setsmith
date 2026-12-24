package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineSearch
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.DayContents
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.CountLoggedRoutineExercisesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveRoutineContentsUseCase
import io.github.tobinstultiens.setsmith.shared.PlanSettings
import io.github.tobinstultiens.setsmith.shared.RoutineDayExerciseUi
import io.github.tobinstultiens.setsmith.shared.RoutineDayUi
import io.github.tobinstultiens.setsmith.shared.exercisePlanOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * The routine view of the exercise picker (GAP-06), opened to add to the workout of the day [date]: which routine's
 * days the picker lists instead of all exercises, and "Log all" of a day. A picker opened anew starts on what the title
 * menu showed last (LOG-12, [SettingsRepository.pickerRoutineId]); the state is loading until that was read. From then
 * on the choice is this picker's own, kept in the [SavedStateHandle] of its navigation entry, so it survives rotation,
 * process death and the picker staying on the back stack. A deleted routine counts as "All exercises".
 *
 * The search text is the picker's ([onQueryChange] is told it); it filters the routine's exercises by the picker's
 * one rule ([RoutineSearch]). What a tap on an exercise does is the picker's own (the route); "Log all" asks
 * [CountLoggedRoutineExercisesUseCase] whether to ask first, as the routine screen does.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = PickerRoutineViewModel.Factory::class)
class PickerRoutineViewModel
    @AssistedInject
    constructor(
        @Assisted private val date: LocalDate,
        private val savedState: SavedStateHandle,
        private val routines: RoutineRepository,
        contents: ObserveRoutineContentsUseCase,
        exercises: ExerciseRepository,
        categories: CategoryRepository,
        private val countLogged: CountLoggedRoutineExercisesUseCase,
        private val settings: SettingsRepository,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(date: LocalDate): PickerRoutineViewModel
        }

        private var logging: Job? = null
        private val query = MutableStateFlow("")

        /** The routine chosen or [ALL_EXERCISES]; null only until the stored choice was read. */
        private val chosenId = savedState.getStateFlow<Long?>(KEY_ROUTINE, null)

        /** The routine listed, null for all exercises; emits nothing before the choice is known. */
        private val shownId: Flow<Long?> =
            combine(routines.observeRoutines(), chosenId.filterNotNull()) { all, chosen ->
                chosen.takeIf { id -> all.any { it.routine.id == id } }
            }.distinctUntilChanged()

        private val days: Flow<List<DayContents>> =
            shownId.flatMapLatest { id -> if (id == null) flowOf(emptyList()) else contents(id) }

        private val catalog: Flow<Pair<Map<Long, Exercise>, Map<Long, Category>>> =
            combine(exercises.observeExercises(), categories.observeCategories()) { all, cats ->
                all.associateBy { it.id } to cats.associateBy { it.id }
            }

        private val planSettings: Flow<PlanSettings> =
            combine(settings.unitSystem, settings.trackEffort, ::PlanSettings)

        private val log: Flow<LongArray?> = savedState.getStateFlow<LongArray?>(KEY_LOG_WARNING, null)
        private val openLog: Flow<Long?> = savedState.getStateFlow<Long?>(KEY_OPEN_LOG, null)

        val uiState: StateFlow<PickerRoutineUiState> =
            combine(
                combine(routines.observeRoutines(), shownId, ::Pair),
                combine(days, catalog, query, planSettings) { days, (byId, categoriesById), text, plan ->
                    RoutineSearch.filter(days, byId, text).map { it.toUi(byId, categoriesById, plan) } to
                        text.isNotBlank()
                },
                combine(log, openLog, ::Pair),
            ) { (all, shown), (rows, isSearching), (warning, open) ->
                PickerRoutineUiState(
                    isLoading = false,
                    routines = all.map { PickerRoutineChoice(it.routine.id, it.routine.name) },
                    routineId = shown,
                    days = rows,
                    isSearching = isSearching,
                    date = date,
                    logWarning = warning?.let { PickerLogWarningUi(it[0], it[1].toInt()) },
                    openLogDayId = open,
                )
            }.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                PickerRoutineUiState(date = date),
            )

        init {
            if (chosenId.value == null) {
                viewModelScope.launch {
                    val stored = settings.pickerRoutineId.first()
                    // A choice made while this was being read wins.
                    if (chosenId.value == null) savedState[KEY_ROUTINE] = stored ?: ALL_EXERCISES
                }
            }
        }

        private fun DayContents.toUi(
            byId: Map<Long, Exercise>,
            categoriesById: Map<Long, Category>,
            plan: PlanSettings,
        ) = RoutineDayUi(
            id = day.id,
            name = day.name,
            exercises =
                exercises.mapNotNull { entry ->
                    val exercise = byId[entry.exerciseId] ?: return@mapNotNull null
                    RoutineDayExerciseUi(
                        id = entry.id,
                        exerciseId = exercise.id,
                        name = exercise.name,
                        categoryColor = categoriesById[exercise.categoryId]?.color ?: 0,
                        setCount = setCounts[entry.id] ?: 0,
                        plan = exercisePlanOf(exercise, sets[entry.id].orEmpty(), plan),
                    )
                },
        )

        /** The picker's search text, which filters the routine's exercises. */
        fun onQueryChange(text: String) {
            query.value = text
        }

        /** Lists the routine [id], or all exercises with null; the next picker opened starts there too. */
        fun onRoutineChosen(id: Long?) {
            savedState[KEY_ROUTINE] = id ?: ALL_EXERCISES
            viewModelScope.launch { settings.setPickerRoutineId(id) }
        }

        /**
         * "Log all" of the day [dayId]: opens the review, or first asks whether to go on when the day's workout
         * already has some of the day's exercises.
         */
        fun onLogAllClick(dayId: Long) {
            if (logging?.isActive == true) return
            logging =
                viewModelScope.launch {
                    val logged = countLogged(dayId, date)
                    if (logged > 0) {
                        savedState[KEY_LOG_WARNING] = longArrayOf(dayId, logged.toLong())
                    } else {
                        savedState[KEY_OPEN_LOG] = dayId
                    }
                }
        }

        /** "Log anyway": the review opens although the workout already has some of the exercises. */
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

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
            const val KEY_ROUTINE = "pickerRoutine"
            const val KEY_LOG_WARNING = "pickerLogWarning"
            const val KEY_OPEN_LOG = "pickerOpenLog"

            /** "All exercises" in the saved state, apart from "not read yet"; routine ids start at 1. */
            const val ALL_EXERCISES = 0L
        }
    }
