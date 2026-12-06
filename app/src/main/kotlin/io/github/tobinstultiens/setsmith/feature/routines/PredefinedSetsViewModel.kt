package io.github.tobinstultiens.setsmith.feature.routines

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.DropToggleRules
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseIncrement
import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.domain.calc.PlanSummary
import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedPlanRules
import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedSetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.RepRangeEdits
import io.github.tobinstultiens.setsmith.core.domain.calc.RepRangeEntry
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.DropSteps
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedDrops
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.PredefinedSetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineDayRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.navigation.RoutineExerciseKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

/**
 * The predefined sets of one exercise of a routine day (RTN-02): [sets] in their order, the entry fields of the
 * exercise's [type], with [weightUnits] and [weightIncrement] as on the Track tab. [selectedId] is the set loaded
 * into the fields for "Update" and "Delete"; [confirmingDelete] is set while the delete confirmation is open.
 * [isFinished] turns true once the routine exercise is gone (removed, or its day or routine deleted).
 *
 * EFF-04: the plan of the set in the fields: the reps as a range ([range]: "from" is the entry's reps), the target
 * [effort] (its row only while [showEffort], "Track effort"), the planned [drops] with a toggle per [dropOptions].
 * [summaries] are the sets' plan lines (same index as [sets]). [routineName] and [dayName] make the subtitle.
 * [confirmingUseForAll] is set while "Use for all sets" asks; [canUseForAll] while a set is selected and there are
 * others.
 */
data class PredefinedSetsUiState(
    val isLoading: Boolean = true,
    val exerciseName: String = "",
    val type: ExerciseType = ExerciseType.WEIGHT_AND_REPS,
    val weightUnits: UnitSystem = UnitSystem.Default,
    val weightIncrement: Double = 0.0,
    val sets: List<PredefinedSet> = emptyList(),
    val entry: PredefinedSetEntryUi = PredefinedSetEntryUi(),
    val selectedId: Long? = null,
    val confirmingDelete: Boolean = false,
    val isFinished: Boolean = false,
    val routineName: String = "",
    val dayName: String = "",
    val range: RepRangeEntry = RepRangeEntry(null, null),
    val effort: Effort? = null,
    val showEffort: Boolean = false,
    val drops: PlannedDrops = PlannedDrops.None,
    val dropOptions: List<Int> = emptyList(),
    val summaries: List<PlanSummary> = emptyList(),
    val confirmingUseForAll: Boolean = false,
) {
    val canUseForAll: Boolean get() = selectedId != null && sets.size > 1
}

/** The plan in the form besides its values (EFF-04): the range's "to", the target effort and the drops. */
private data class FormPlan(
    val repsMax: Int?,
    val effort: Effort?,
    val drops: PlannedDrops,
)

/**
 * Edits the predefined sets of one routine exercise: adds the entry fields as a set at the end, loads a set into the
 * fields to change or delete it, and reorders. Every change is stored at once, one at a time in the order asked. The
 * fields start with the last set's values and plan ("Add" then repeats it); an empty field is a blank value, filled in
 * from the last workout when the routine is logged. The fields hold stored units (kilograms, metres, seconds) in the
 * [SavedStateHandle], so an open edit survives rotation and the app being killed.
 *
 * EFF-04: the form also plans the set: the reps as a range by [RepRangeEdits] (a step applies the rule at once, a
 * typed "to" when stored), a target effort and planned drops ([DropToggleRules.toggledDrop]); "Add" and "Update"
 * store the values and then the plan. "Use for all sets" stores the form over the selected set and then gives every
 * other set its reps and effort target ([PredefinedSetRepository.applyRangeAndEffortToAll]).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = PredefinedSetsViewModel.Factory::class)
class PredefinedSetsViewModel
    @AssistedInject
    constructor(
        @Assisted private val key: RoutineExerciseKey,
        routineExercises: RoutineExerciseRepository,
        days: RoutineDayRepository,
        routines: RoutineRepository,
        private val predefinedSets: PredefinedSetRepository,
        exercises: ExerciseRepository,
        settings: SettingsRepository,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private val ordering = Mutex()
        private val sets = predefinedSets.observePredefinedSets(key.routineExerciseId)

        private val exercise: Flow<Exercise?> =
            routineExercises.observeDayExercise(key.routineExerciseId).flatMapLatest { entry ->
                if (entry == null) {
                    flowOf(null)
                } else {
                    exercises.observeExercises().map { all -> all.firstOrNull { it.id == entry.exerciseId } }
                }
            }

        // The unit this exercise's weights are shown and entered in, and its step, as on the Track tab.
        private val units: StateFlow<Pair<UnitSystem, Double>> =
            combine(exercise, settings.unitSystem, ::Pair)
                .flatMapLatest { (exercise, appSystem) ->
                    val system = WeightUnitRules.resolve(exercise.weightUnitSetting(), appSystem)
                    settings.weightIncrement(system).map { appIncrement ->
                        system to ExerciseIncrement.resolve(exercise?.weightIncrementKg, system, appIncrement)
                    }
                }.stateIn(viewModelScope, SharingStarted.Eagerly, UnitSystem.Default to 0.0)

        // The subtitle: the routine's and the day's names.
        private val names: Flow<Pair<String, String>> =
            routineExercises.observeDayExercise(key.routineExerciseId).flatMapLatest { entry ->
                if (entry == null) {
                    flowOf("" to "")
                } else {
                    days.observeDay(entry.dayId).flatMapLatest { day ->
                        if (day == null) {
                            flowOf("" to "")
                        } else {
                            routines.observeRoutine(day.routineId).map { it?.name.orEmpty() to day.name }
                        }
                    }
                }
            }

        private val plan: Flow<FormPlan> =
            combine(
                savedState.getStateFlow<Int?>(KEY_REPS_MAX, null),
                savedState.getStateFlow<Int?>(KEY_EFFORT, null),
                savedState.getStateFlow<String?>(KEY_DROPS, null),
            ) { max, effort, drops -> FormPlan(max, effort?.let(Effort::of), PlannedDrops.ofStored(drops)) }

        private val effortSettings: Flow<Pair<Boolean, DropSteps>> =
            combine(settings.trackEffort, settings.dropSteps, ::Pair)

        private val stored: Flow<PredefinedSetValues> =
            combine(
                savedState.getStateFlow<Double?>(KEY_WEIGHT_KG, null),
                savedState.getStateFlow<Int?>(KEY_REPS, null),
                savedState.getStateFlow<Double?>(KEY_DISTANCE_METRES, null),
                savedState.getStateFlow(KEY_DISTANCE_UNIT, DistanceUnit.METRES.name),
                savedState.getStateFlow<Long?>(KEY_DURATION_SECONDS, null),
            ) { weight, reps, metres, unit, seconds ->
                PredefinedSetValues(weight, reps, metres, DistanceUnit.valueOf(unit), seconds)
            }

        private data class Selection(
            val selectedId: Long?,
            val confirmingDelete: Boolean,
            val ready: Boolean,
            val confirmingUseForAll: Boolean,
        )

        private val selection: Flow<Selection> =
            combine(
                savedState.getStateFlow<Long?>(KEY_SELECTED, null),
                savedState.getStateFlow(KEY_CONFIRMING_DELETE, false),
                savedState.getStateFlow(KEY_READY, false),
                savedState.getStateFlow(KEY_CONFIRMING_ALL, false),
                ::Selection,
            )

        private data class Extras(
            val names: Pair<String, String>,
            val plan: FormPlan,
            val trackEffort: Boolean,
            val dropSteps: DropSteps,
        )

        private val extras: Flow<Extras> =
            combine(names, plan, effortSettings) { names, plan, (track, steps) -> Extras(names, plan, track, steps) }

        private data class Loaded(
            val exercise: Exercise?,
            val sets: List<PredefinedSet>,
            val units: Pair<UnitSystem, Double>,
            val values: PredefinedSetValues,
            val selection: Selection,
        )

        val uiState: StateFlow<PredefinedSetsUiState> =
            combine(
                combine(exercise, sets, units, stored, selection, ::Loaded),
                extras,
            ) { loaded, extras ->
                val exercise = loaded.exercise
                val sets = loaded.sets
                val values = loaded.values
                val selection = loaded.selection
                val (system, increment) = loaded.units
                val type = exercise?.type ?: ExerciseType.WEIGHT_AND_REPS
                // Only a set that is still there stays selected.
                val selected = selection.selectedId?.takeIf { id -> sets.any { it.id == id } }
                PredefinedSetsUiState(
                    isLoading = !selection.ready && exercise != null,
                    exerciseName = exercise?.name.orEmpty(),
                    type = type,
                    weightUnits = system,
                    weightIncrement = increment,
                    sets = sets,
                    entry = SetEntryEdits.shown(values, system),
                    selectedId = selected,
                    confirmingDelete = selection.confirmingDelete && selected != null,
                    isFinished = exercise == null,
                    routineName = extras.names.first,
                    dayName = extras.names.second,
                    range = RepRangeEntry(values.reps, extras.plan.repsMax),
                    effort = extras.plan.effort,
                    showEffort = extras.trackEffort,
                    drops = extras.plan.drops,
                    dropOptions = DropToggleRules.dropOptions(extras.dropSteps, extras.plan.drops),
                    summaries = sets.map { PredefinedPlanRules.summary(it, type, extras.trackEffort) },
                    confirmingUseForAll = selection.confirmingUseForAll && selected != null && sets.size > 1,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PredefinedSetsUiState())

        init {
            // The fields start with the last set's values, once: not again after rotation or the app being killed.
            if (savedState.get<Boolean>(KEY_READY) != true) {
                viewModelScope.launch {
                    val last = sets.first().lastOrNull()
                    if (savedState.get<Boolean>(KEY_READY) != true) {
                        setFields(last?.values ?: PredefinedSetValues.Blank)
                        setPlan(last?.plan ?: PredefinedSetPlan.None)
                        savedState[KEY_READY] = true
                    }
                }
            }
        }

        private val current: PredefinedSetValues
            get() =
                PredefinedSetValues(
                    weightKg = savedState[KEY_WEIGHT_KG],
                    reps = savedState[KEY_REPS],
                    distanceMetres = savedState[KEY_DISTANCE_METRES],
                    distanceUnit = DistanceUnit.valueOf(savedState[KEY_DISTANCE_UNIT] ?: DistanceUnit.METRES.name),
                    durationSeconds = savedState[KEY_DURATION_SECONDS],
                )

        private fun setFields(values: PredefinedSetValues) {
            savedState[KEY_WEIGHT_KG] = values.weightKg
            savedState[KEY_REPS] = values.reps
            savedState[KEY_DISTANCE_METRES] = values.distanceMetres
            // A blank distance keeps the unit the field shows.
            savedState[KEY_DISTANCE_UNIT] = (values.distanceUnit ?: current.distanceUnit ?: DistanceUnit.METRES).name
            savedState[KEY_DURATION_SECONDS] = values.durationSeconds
        }

        private val currentPlan: PredefinedSetPlan
            get() =
                PredefinedSetPlan(
                    repsMax = savedState[KEY_REPS_MAX],
                    effort = savedState.get<Int>(KEY_EFFORT)?.let(Effort::of),
                    drops = PlannedDrops.ofStored(savedState[KEY_DROPS]),
                )

        private fun setPlan(plan: PredefinedSetPlan) {
            savedState[KEY_REPS_MAX] = plan.repsMax
            savedState[KEY_EFFORT] = plan.effort?.value
            savedState[KEY_DROPS] = plan.drops.code
        }

        private val currentRange: RepRangeEntry get() = RepRangeEntry(savedState[KEY_REPS], savedState[KEY_REPS_MAX])

        private fun setRange(range: RepRangeEntry) {
            savedState[KEY_REPS] = range.from
            savedState[KEY_REPS_MAX] = range.to
        }

        /** The weight field changed to [weight] in the unit the screen shows; null when emptied. */
        fun onWeightChange(weight: Double?) = setFields(SetEntryEdits.weight(current, weight, units.value.first))

        /** The reps field changed to [reps]; reps are whole numbers. Null when emptied. */
        fun onRepsChange(reps: Double?) = setFields(SetEntryEdits.reps(current, reps))

        /** "From" of the reps was typed as [value] (EFF-04); null when emptied. */
        fun onRepsFromTyped(value: Int?) = setRange(RepRangeEdits.from(currentRange, value?.coerceAtLeast(0)))

        /** "To" of the reps was typed as [value] (EFF-04); kept as typed until stored. */
        fun onRepsToTyped(value: Int?) = setRange(RepRangeEdits.typedTo(currentRange, value?.coerceAtLeast(0)))

        /** The minus or plus of "from" ([by] -1 or 1). */
        fun onRepsFromStep(by: Int) = setRange(RepRangeEdits.stepFrom(RepRangeEdits.normalized(currentRange), by))

        /** The minus or plus of "to" ([by] -1 or 1). */
        fun onRepsToStep(by: Int) = setRange(RepRangeEdits.stepTo(RepRangeEdits.normalized(currentRange), by))

        /** The target effort was chosen, or cleared with null (EFF-04). */
        fun onEffortSelect(effort: Effort?) {
            savedState[KEY_EFFORT] = effort?.value
        }

        /** The drop toggle [percent] was tapped: on when off, off when on (EFF-04). */
        fun onDropToggle(percent: Int) {
            savedState[KEY_DROPS] = DropToggleRules.toggledDrop(currentPlan.drops, percent).code
        }

        /** The distance field changed to [distance] in the distance unit the screen shows; null when emptied. */
        fun onDistanceChange(distance: Double?) = setFields(SetEntryEdits.distance(current, distance))

        /** The distance unit changed to [unit]; the number in the field stays, it now means [unit]. */
        fun onDistanceUnitChange(unit: DistanceUnit) = setFields(SetEntryEdits.distanceUnit(current, unit))

        /** The time entry changed to [seconds]; null when all its fields were emptied. */
        fun onDurationChange(seconds: Long?) = setFields(SetEntryEdits.duration(current, seconds))

        /** Empties every field and the plan: a set added now is blank throughout. */
        fun onClear() {
            setFields(PredefinedSetValues.Blank)
            setPlan(PredefinedSetPlan.None)
        }

        /** The form as it is stored: the range made one (a typed "to" below "from" pulls it down). */
        private fun normalizeForm(): Pair<PredefinedSetValues, PredefinedSetPlan> {
            setRange(RepRangeEdits.normalized(currentRange))
            return current to currentPlan
        }

        /**
         * Adds the fields as a new set after the others, with its plan; the fields keep their values. The values are
         * those of the tap: an edit typed while an earlier change is still being written does not change this set.
         */
        fun onAdd() {
            val (values, plan) = normalizeForm()
            change { type ->
                val id = predefinedSets.addPredefinedSet(key.routineExerciseId, values.forStorage(type))
                if (id != null && plan != PredefinedSetPlan.None) predefinedSets.updatePredefinedSetPlan(id, plan, type)
            }
        }

        /** Loads the set into the fields, or deselects it if it already is selected. */
        fun onSetClick(id: Long) {
            if (savedState.get<Long>(KEY_SELECTED) == id) {
                savedState[KEY_SELECTED] = null
                return
            }
            val set = uiState.value.sets.firstOrNull { it.id == id } ?: return
            setFields(set.values)
            setPlan(set.plan)
            savedState[KEY_SELECTED] = id
        }

        /** Stores the fields and the plan as they are at the tap over the selected set and deselects it. */
        fun onUpdate() {
            val id = savedState.get<Long>(KEY_SELECTED) ?: return
            val (values, plan) = normalizeForm()
            savedState[KEY_SELECTED] = null
            change { type -> store(id, values, plan, type) }
        }

        private suspend fun store(
            id: Long,
            values: PredefinedSetValues,
            plan: PredefinedSetPlan,
            type: ExerciseType,
        ) {
            if (predefinedSets.updatePredefinedSet(id, values.forStorage(type))) {
                predefinedSets.updatePredefinedSetPlan(id, plan, type)
            }
        }

        /** "Use for all sets" in the menu: asks first, naming how many sets (EFF-04). */
        fun onUseForAllClick() {
            if (uiState.value.canUseForAll) savedState[KEY_CONFIRMING_ALL] = true
        }

        fun onDismissUseForAll() {
            savedState[KEY_CONFIRMING_ALL] = false
        }

        /**
         * Stores the form over the selected set, then gives every other set of the exercise its reps and effort
         * target; their weights, other values and drops stay. The set stays selected.
         */
        fun onConfirmUseForAll() {
            savedState[KEY_CONFIRMING_ALL] = false
            val id = savedState.get<Long>(KEY_SELECTED) ?: return
            val (values, plan) = normalizeForm()
            change { type ->
                store(id, values, plan, type)
                predefinedSets.applyRangeAndEffortToAll(id)
            }
        }

        fun onDeleteClick() {
            if (savedState.get<Long>(KEY_SELECTED) != null) savedState[KEY_CONFIRMING_DELETE] = true
        }

        fun onDismissDelete() {
            savedState[KEY_CONFIRMING_DELETE] = false
        }

        /** Deletes the selected set; the fields keep its values, so "Add" brings it back. */
        fun onConfirmDelete() {
            savedState[KEY_CONFIRMING_DELETE] = false
            val id = savedState.get<Long>(KEY_SELECTED) ?: return
            savedState[KEY_SELECTED] = null
            change { predefinedSets.deletePredefinedSet(id) }
        }

        /** Stores the sets in the order [ids] (a drop), as one write. */
        fun onReorder(ids: List<Long>) {
            change { predefinedSets.reorderPredefinedSets(key.routineExerciseId, ids) }
        }

        /** Moves the set [id] [by] places (negative is up), for TalkBack's move actions. */
        fun onMove(
            id: Long,
            by: Int,
        ) {
            change {
                val ids = sets.first().map { it.id }
                val from = ids.indexOf(id)
                val moved = ListOrdering.move(ids, from, from + by)
                if (moved != ids) predefinedSets.reorderPredefinedSets(key.routineExerciseId, moved)
            }
        }

        /** Runs [block] with the exercise's type, one change at a time, and not once the routine exercise is gone. */
        private fun change(block: suspend (ExerciseType) -> Unit) {
            viewModelScope.launch {
                ordering.withLock {
                    val type = exercise.first()?.type ?: return@withLock
                    block(type)
                }
            }
        }

        @AssistedFactory
        interface Factory {
            fun create(key: RoutineExerciseKey): PredefinedSetsViewModel
        }

        private companion object {
            const val KEY_READY = "ready"
            const val KEY_WEIGHT_KG = "weightKg"
            const val KEY_REPS = "reps"
            const val KEY_DISTANCE_METRES = "distanceMetres"
            const val KEY_DISTANCE_UNIT = "distanceUnit"
            const val KEY_DURATION_SECONDS = "durationSeconds"
            const val KEY_SELECTED = "selected"
            const val KEY_CONFIRMING_DELETE = "confirmingDelete"
            const val KEY_REPS_MAX = "repsMax"
            const val KEY_EFFORT = "effort"
            const val KEY_DROPS = "drops"
            const val KEY_CONFIRMING_ALL = "confirmingUseForAll"
        }
    }

private fun Exercise?.weightUnitSetting() = this?.weightUnit ?: ExerciseWeightUnit.APP_DEFAULT

/** Only the fields of [type] are stored; a distance always with its unit. */
private fun PredefinedSetValues.forStorage(type: ExerciseType) = PredefinedSetRules.forType(this, type)
