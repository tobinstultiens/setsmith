package io.github.tobinstultiens.setsmith.feature.progress.goals

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalRules
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalUnits
import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.GoalRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDate

/**
 * Drives the goals screen (PRG-07) and the goals tab of an exercise's progress screen (UI-07), which is the same with
 * an [exerciseId]: only that exercise's goals are listed, and a new goal is for it. The goals with their current
 * values and progress, and adding, changing, deleting and reordering them. The current values, units, progress and states come from the domain ([GoalsState]); this
 * class keeps what the user is doing.
 *
 * The open form (every field of it), the open panel and the open delete confirmation are kept in [SavedStateHandle],
 * so they survive rotation and the app being killed. The form's target is kept in the stored unit (kilograms,
 * metres, reps, seconds), so it keeps its meaning when the unit system changes while the form is open.
 */
@HiltViewModel(assistedFactory = GoalsViewModel.Factory::class)
class GoalsViewModel
    @AssistedInject
    constructor(
        @Assisted private val exerciseId: Long?,
        private val savedState: SavedStateHandle,
        private val goals: GoalRepository,
        private val exercises: ExerciseRepository,
        private val settings: SettingsRepository,
        clock: Clock,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(exerciseId: Long?): GoalsViewModel
        }

        // One write at a time, so two quick taps on Save store one goal, and reorders do not interleave.
        private val writing = Mutex()

        // Form edits that read the repositories run one at a time, in the order they were made (the mutex is fair),
        // so a target typed right after picking an exercise is converted with that exercise's units.
        private val editing = Mutex()

        val uiState: StateFlow<GoalsUiState> =
            combine(
                GoalsState.goalData(goals, exercises, settings),
                GoalsState.formFields(savedState),
                combine(
                    savedState.getStateFlow<Long?>(KEY_PANEL, null),
                    savedState.getStateFlow<Long?>(KEY_DELETING, null),
                    ::Pair,
                ),
            ) { data, fields, (panel, deleting) ->
                val shown =
                    if (exerciseId == null) {
                        data
                    } else {
                        data.copy(goals = data.goals.filter { it.exerciseId == exerciseId })
                    }
                val rows = GoalsState.rows(shown, LocalDate.now(clock))
                GoalsUiState(
                    isLoading = false,
                    rows = rows,
                    form = fields?.let { GoalsState.form(it, data).copy(exerciseFixed = exerciseId != null) },
                    panel = rows.firstOrNull { it.id == panel },
                    deleting = rows.firstOrNull { it.id == deleting },
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), GoalsUiState())

        /**
         * An exercise was picked: with no form open a new goal's form opens for it, otherwise it becomes the form's
         * exercise. The goal type stays if the exercise can have it, otherwise the first type it can have is chosen;
         * the target is cleared when it would measure something else.
         */
        fun onExercisePicked(exerciseId: Long) {
            edit {
                val exercise = exercises.getExercise(exerciseId) ?: return@edit
                val appSystem = settings.unitSystem.first()
                val unit = GoalUnits.distanceUnit(exercises.getLoggedSets(exerciseId), appSystem)
                if (savedState.get<Long>(KEY_FORM) == null) openForm(NEW_GOAL)
                val kept = savedType()?.takeIf { it.appliesTo(exercise.type) }
                val type = kept ?: GoalType.forType(exercise.type).firstOrNull()
                if (type?.measure != savedType()?.measure) savedState[KEY_TARGET] = null
                savedState[KEY_EXERCISE] = exerciseId
                savedState[KEY_TYPE] = type?.name
                savedState[KEY_DISTANCE_UNIT] = unit.name
                savedState[KEY_REFUSED] = false
            }
        }

        /**
         * The add button of the exercise's own goals tab: the form of a new goal opens with the tab's exercise
         * already chosen. Without such an exercise (the global list) it does nothing: the exercise is picked first.
         */
        fun onAddClick() {
            exerciseId?.let(::onExercisePicked)
        }

        /** Opens the form of the goal [id] with its values. */
        fun onChangeClick(id: Long) {
            edit {
                val goal = goals.observeGoals().first().firstOrNull { it.id == id } ?: return@edit
                val appSystem = settings.unitSystem.first()
                val sets = goals.observeGoalSets().first().filter { it.exerciseId == goal.exerciseId }
                openForm(goal.id)
                savedState[KEY_EXERCISE] = goal.exerciseId
                savedState[KEY_TYPE] = goal.type.name
                savedState[KEY_TARGET] = goal.target
                savedState[KEY_START] = goal.start?.toString()
                savedState[KEY_END] = goal.end?.toString()
                savedState[KEY_DISTANCE_UNIT] = GoalUnits.distanceUnit(sets, appSystem).name
            }
        }

        /** The goal type was chosen; a target of another measure is cleared. */
        fun onTypeChange(type: GoalType) {
            edit {
                if (type.measure != savedType()?.measure) savedState[KEY_TARGET] = null
                savedState[KEY_TYPE] = type.name
                savedState[KEY_REFUSED] = false
            }
        }

        /**
         * The target was typed in the unit the form shows ([GoalFormState.target]); null when the field is empty. It
         * is converted with the units of the form's exercise as they are now (its weight unit resolved with the app's
         * unit system, and the form's distance unit), read here rather than from the last shown state, which can
         * still be the previous exercise's or the previous unit system's.
         */
        fun onTargetChange(shown: Double?) {
            edit {
                val measure = savedType()?.measure ?: return@edit
                val exerciseId = savedState.get<Long>(KEY_EXERCISE) ?: return@edit
                val exercise = exercises.getExercise(exerciseId) ?: return@edit
                val appSystem = settings.unitSystem.first()
                val weightUnit = WeightUnitRules.resolve(exercise.weightUnit, appSystem)
                val distanceUnit =
                    DistanceUnit.entries.firstOrNull { it.name == savedState.get<String>(KEY_DISTANCE_UNIT) }
                        ?: DistanceUnit.defaultFor(appSystem)
                savedState[KEY_TARGET] = shown?.let { GoalUnits.toStored(it, measure, weightUnit, distanceUnit) }
                savedState[KEY_REFUSED] = false
            }
        }

        /** The target time was entered; null when the fields are empty. */
        fun onTargetSecondsChange(seconds: Long?) {
            edit {
                savedState[KEY_TARGET] = seconds?.toDouble()
                savedState[KEY_REFUSED] = false
            }
        }

        fun onStartChange(date: LocalDate?) {
            savedState[KEY_START] = date?.toString()
        }

        fun onEndChange(date: LocalDate?) {
            savedState[KEY_END] = date?.toString()
        }

        /**
         * Stores the form's goal when [GoalRules] accepts it and closes the form; otherwise the errors are shown at
         * their fields. When the repository stores nothing (the exercise was deleted or changed type meanwhile) the
         * form stays open and says so.
         */
        fun onSave() {
            // After the form edits made before it, so a target typed just before Save is the one stored.
            edit {
                writing.withLock {
                    val formId = savedState.get<Long>(KEY_FORM) ?: return@withLock
                    val goal = formGoal(formId)
                    val hasErrors =
                        GoalRules.targetError(savedState.get<Double>(KEY_TARGET)) != null ||
                            GoalRules.datesError(goal?.start, goal?.end) != null
                    if (goal == null || hasErrors) {
                        savedState[KEY_TRIED] = true
                        return@withLock
                    }
                    val stored = if (formId == NEW_GOAL) goals.addGoal(goal) != null else goals.updateGoal(goal)
                    if (stored) closeForm() else savedState[KEY_REFUSED] = true
                }
            }
        }

        fun onDismissForm() = closeForm()

        /** Opens the panel with what is behind the goal [id]'s current value. */
        fun onGoalClick(id: Long) {
            savedState[KEY_PANEL] = id
        }

        fun onDismissPanel() {
            savedState[KEY_PANEL] = null
        }

        /** Asks to confirm deleting the goal [id]. */
        fun onDeleteClick(id: Long) {
            savedState[KEY_DELETING] = id
        }

        /** Delete in the overflow menu of the open form: closes it and asks to confirm deleting the goal it changes. */
        fun onDeleteFromForm() {
            val id = savedState.get<Long>(KEY_FORM)?.takeIf { it != NEW_GOAL } ?: return
            closeForm()
            onDeleteClick(id)
        }

        fun onConfirmDelete() {
            val id = savedState.get<Long>(KEY_DELETING) ?: return
            savedState[KEY_DELETING] = null
            if (savedState.get<Long>(KEY_PANEL) == id) savedState[KEY_PANEL] = null
            viewModelScope.launch { writing.withLock { goals.deleteGoal(id) } }
        }

        fun onDismissDelete() {
            savedState[KEY_DELETING] = null
        }

        /** Stores [ids] as the order of the goals, after a drag. */
        fun onReorder(ids: List<Long>) {
            viewModelScope.launch {
                writing.withLock {
                    if (ids != goals.observeGoals().first().map { it.id }) goals.reorderGoals(ids)
                }
            }
        }

        /** Moves the goal [id] [by] places (negative is up), for TalkBack's move actions. */
        fun onMove(
            id: Long,
            by: Int,
        ) {
            viewModelScope.launch {
                writing.withLock {
                    val ids = goals.observeGoals().first().map { it.id }
                    val from = ids.indexOf(id)
                    if (from < 0) return@withLock
                    val moved = ListOrdering.move(ids, from, from + by)
                    if (moved != ids) goals.reorderGoals(moved)
                }
            }
        }

        /** The goal the form describes, or null while it has no exercise, type or target. */
        private fun formGoal(formId: Long): Goal? {
            val exerciseId = savedState.get<Long>(KEY_EXERCISE)
            val type = savedType()
            val target = savedState.get<Double>(KEY_TARGET)
            return if (exerciseId == null || type == null || target == null) {
                null
            } else {
                Goal(
                    id = if (formId == NEW_GOAL) 0 else formId,
                    exerciseId = exerciseId,
                    type = type,
                    target = target,
                    start = GoalsState.parseDate(savedState.get<String>(KEY_START)),
                    end = GoalsState.parseDate(savedState.get<String>(KEY_END)),
                )
            }
        }

        /** Runs a form edit after the ones made before it; see [editing]. */
        private fun edit(block: suspend () -> Unit) {
            viewModelScope.launch { editing.withLock { block() } }
        }

        private fun savedType(): GoalType? =
            GoalType.entries.firstOrNull { it.name == savedState.get<String>(KEY_TYPE) }

        private fun openForm(id: Long) {
            FORM_KEYS.forEach { savedState[it] = null }
            savedState[KEY_TRIED] = false
            savedState[KEY_REFUSED] = false
            savedState[KEY_FORM] = id
        }

        private fun closeForm() {
            savedState[KEY_FORM] = null
            FORM_KEYS.forEach { savedState[it] = null }
            savedState[KEY_TRIED] = false
            savedState[KEY_REFUSED] = false
        }

        internal companion object {
            /** The form's id for a goal that is not stored yet. */
            const val NEW_GOAL = 0L

            const val KEY_FORM = "goalForm"
            const val KEY_EXERCISE = "goalExercise"
            const val KEY_TYPE = "goalType"
            const val KEY_TARGET = "goalTarget"
            const val KEY_START = "goalStart"
            const val KEY_END = "goalEnd"
            const val KEY_DISTANCE_UNIT = "goalDistanceUnit"
            const val KEY_TRIED = "goalTried"
            const val KEY_REFUSED = "goalRefused"
            const val KEY_PANEL = "goalPanel"
            const val KEY_DELETING = "goalDeleting"

            private val FORM_KEYS =
                listOf(KEY_EXERCISE, KEY_TYPE, KEY_TARGET, KEY_START, KEY_END, KEY_DISTANCE_UNIT)

            private const val STOP_TIMEOUT_MILLIS = 5_000L
        }
    }
