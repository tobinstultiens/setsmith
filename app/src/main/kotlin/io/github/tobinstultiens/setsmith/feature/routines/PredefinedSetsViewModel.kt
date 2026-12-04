package io.github.tobinstultiens.setsmith.feature.routines

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.DistanceConversion
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseIncrement
import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedSetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.PredefinedSetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineExerciseRepository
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
import kotlin.math.roundToInt

/**
 * The fields of a predefined set as the editor shows them: in the exercise's weight unit and in [distanceUnit]; null
 * is a blank field.
 */
data class PredefinedSetEntryUi(
    val weight: Double? = null,
    val reps: Int? = null,
    val distance: Double? = null,
    val distanceUnit: DistanceUnit = DistanceUnit.METRES,
    val durationSeconds: Long? = null,
)

/**
 * The predefined sets of one exercise of a routine day (RTN-02): [sets] in their order, the entry fields of the
 * exercise's [type], with [weightUnits] and [weightIncrement] as on the Track tab. [selectedId] is the set loaded
 * into the fields for "Update" and "Delete"; [confirmingDelete] is set while the delete confirmation is open.
 * [isFinished] turns true once the routine exercise is gone (removed, or its day or routine deleted).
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
)

/**
 * Edits the predefined sets of one routine exercise: adds the entry fields as a set at the end, loads a set into the
 * fields to change or delete it, and reorders. Every change is stored at once, one at a time in the order asked. The
 * fields start with the last set's values ("Add" then repeats it); an empty field is a blank value, filled in from the
 * last workout when the routine is logged. The fields hold stored units (kilograms, metres, seconds) in the
 * [SavedStateHandle], so an open edit survives rotation and the app being killed.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = PredefinedSetsViewModel.Factory::class)
class PredefinedSetsViewModel
    @AssistedInject
    constructor(
        @Assisted private val key: RoutineExerciseKey,
        routineExercises: RoutineExerciseRepository,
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
        )

        private val selection: Flow<Selection> =
            combine(
                savedState.getStateFlow<Long?>(KEY_SELECTED, null),
                savedState.getStateFlow(KEY_CONFIRMING_DELETE, false),
                savedState.getStateFlow(KEY_READY, false),
                ::Selection,
            )

        val uiState: StateFlow<PredefinedSetsUiState> =
            combine(
                exercise,
                sets,
                units,
                stored,
                selection,
            ) { exercise, sets, (system, increment), values, selection ->
                // Only a set that is still there stays selected.
                val selected = selection.selectedId?.takeIf { id -> sets.any { it.id == id } }
                PredefinedSetsUiState(
                    isLoading = !selection.ready && exercise != null,
                    exerciseName = exercise?.name.orEmpty(),
                    type = exercise?.type ?: ExerciseType.WEIGHT_AND_REPS,
                    weightUnits = system,
                    weightIncrement = increment,
                    sets = sets,
                    entry = values.shownIn(system),
                    selectedId = selected,
                    confirmingDelete = selection.confirmingDelete && selected != null,
                    isFinished = exercise == null,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PredefinedSetsUiState())

        init {
            // The fields start with the last set's values, once: not again after rotation or the app being killed.
            if (savedState.get<Boolean>(KEY_READY) != true) {
                viewModelScope.launch {
                    val last = sets.first().lastOrNull()?.values ?: PredefinedSetValues.Blank
                    if (savedState.get<Boolean>(KEY_READY) != true) {
                        setFields(last)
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

        /** The weight field changed to [weight] in the unit the screen shows; null when emptied. */
        fun onWeightChange(weight: Double?) {
            val system = units.value.first
            val kilograms = current.weightKg
            savedState[KEY_WEIGHT_KG] =
                when {
                    weight == null -> null
                    kilograms == null -> UnitConverter.toStoredKilograms(weight, system)
                    else -> UnitConverter.storedAfterEdit(kilograms, weight, system)
                }
        }

        /** The reps field changed to [reps]; reps are whole numbers. Null when emptied. */
        fun onRepsChange(reps: Double?) {
            savedState[KEY_REPS] = reps?.roundToInt()?.coerceAtLeast(0)
        }

        /** The distance field changed to [distance] in the distance unit the screen shows; null when emptied. */
        fun onDistanceChange(distance: Double?) {
            val unit = current.distanceUnit ?: DistanceUnit.METRES
            val metres = current.distanceMetres
            savedState[KEY_DISTANCE_METRES] =
                when {
                    distance == null -> null
                    metres == null -> DistanceConversion.toStoredMetres(distance, unit)
                    else -> DistanceConversion.storedAfterEdit(metres, distance, unit)
                }
        }

        /** The distance unit changed to [unit]; the number in the field stays, it now means [unit]. */
        fun onDistanceUnitChange(unit: DistanceUnit) {
            val previous = current.distanceUnit ?: DistanceUnit.METRES
            val shown = current.distanceMetres?.let { DistanceConversion.toDisplay(it, previous) }
            savedState[KEY_DISTANCE_UNIT] = unit.name
            savedState[KEY_DISTANCE_METRES] = shown?.let { DistanceConversion.toStoredMetres(it, unit) }
        }

        /** The time entry changed to [seconds]; null when all its fields were emptied. */
        fun onDurationChange(seconds: Long?) {
            savedState[KEY_DURATION_SECONDS] = seconds?.coerceAtLeast(0)
        }

        /** Empties every field: a set added now is blank throughout. */
        fun onClear() = setFields(PredefinedSetValues.Blank)

        /**
         * Adds the fields as a new set after the others; the fields keep their values. The values are those of the
         * tap: an edit typed while an earlier change is still being written does not change this set.
         */
        fun onAdd() {
            val values = current
            change { type -> predefinedSets.addPredefinedSet(key.routineExerciseId, values.forStorage(type)) }
        }

        /** Loads the set into the fields, or deselects it if it already is selected. */
        fun onSetClick(id: Long) {
            if (savedState.get<Long>(KEY_SELECTED) == id) {
                savedState[KEY_SELECTED] = null
                return
            }
            val set = uiState.value.sets.firstOrNull { it.id == id } ?: return
            setFields(set.values)
            savedState[KEY_SELECTED] = id
        }

        /** Stores the fields as they are at the tap over the selected set and deselects it. */
        fun onUpdate() {
            val id = savedState.get<Long>(KEY_SELECTED) ?: return
            val values = current
            savedState[KEY_SELECTED] = null
            change { type -> predefinedSets.updatePredefinedSet(id, values.forStorage(type)) }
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
        }
    }

private fun Exercise?.weightUnitSetting() = this?.weightUnit ?: ExerciseWeightUnit.APP_DEFAULT

/** Only the fields of [type] are stored; a distance always with its unit. */
private fun PredefinedSetValues.forStorage(type: ExerciseType) = PredefinedSetRules.forType(this, type)

/** The values as the fields show them: the weight in [system], the distance in its own unit. */
private fun PredefinedSetValues.shownIn(system: UnitSystem): PredefinedSetEntryUi {
    val unit = distanceUnit ?: DistanceUnit.METRES
    return PredefinedSetEntryUi(
        weight = weightKg?.let { UnitConverter.toDisplayWeight(it, system) },
        reps = reps,
        distance = distanceMetres?.let { DistanceConversion.toDisplay(it, unit) },
        distanceUnit = unit,
        durationSeconds = durationSeconds,
    )
}
