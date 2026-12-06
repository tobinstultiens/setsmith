package io.github.tobinstultiens.setsmith.feature.log.copy

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.DistanceConversion
import io.github.tobinstultiens.setsmith.core.domain.calc.DropChains
import io.github.tobinstultiens.setsmith.core.domain.calc.SetValidation
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTicks
import io.github.tobinstultiens.setsmith.core.domain.model.CopyPick
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.SupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopyWorkoutUseCase
import io.github.tobinstultiens.setsmith.navigation.CopyWorkoutKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Drives the copy screen (LOG-08): the sets of the source day, all ticked, to untick, change for the copy only and
 * copy to the target day. The source day is observed, so it is shown as it is now; Copy sends what the screen shows,
 * and if the day changed in between nothing is copied and the message says so. The unticked sets, the changed values,
 * the open editor with its fields and the message are kept in [SavedStateHandle], so they survive rotation and the
 * app being killed.
 */
@HiltViewModel(assistedFactory = CopyWorkoutViewModel.Factory::class)
class CopyWorkoutViewModel
    @AssistedInject
    constructor(
        private val savedState: SavedStateHandle,
        settings: SettingsRepository,
        workouts: WorkoutRepository,
        exercises: ExerciseRepository,
        supersets: SupersetRepository,
        private val copyWorkout: CopyWorkoutUseCase,
        @Assisted key: CopyWorkoutKey,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(key: CopyWorkoutKey): CopyWorkoutViewModel
        }

        private val source = LocalDate.parse(key.sourceDate)
        private val target = LocalDate.parse(key.targetDate)

        private val unticked = savedState.getStateFlow(UNTICKED, LongArray(0))
        private val edits = savedState.getStateFlow(EDITS, "")
        private val editor =
            combine(
                savedState.getStateFlow(EDITOR_SET, NO_SET),
                savedState.getStateFlow(DRAFT_WEIGHT_KG, 0.0),
                savedState.getStateFlow(DRAFT_REPS, 0),
                savedState.getStateFlow(DRAFT_DISTANCE_METRES, 0.0),
                combine(
                    savedState.getStateFlow(DRAFT_DISTANCE_UNIT, DistanceUnit.METRES.name),
                    savedState.getStateFlow(DRAFT_DURATION_SECONDS, 0L),
                    ::Pair,
                ),
            ) { setId, weightKg, reps, distanceMetres, (unit, seconds) ->
                Draft(setId, SetValues(weightKg, reps, distanceMetres, DistanceUnit.valueOf(unit), seconds))
            }
        private val message = savedState.getStateFlow<String?>(MESSAGE, null)
        private val finished = savedState.getStateFlow(FINISHED, false)
        private val copying = MutableStateFlow(false)

        val uiState: StateFlow<CopyWorkoutUiState> =
            combine(
                combine(
                    workouts.observeSetsOn(source),
                    exercises.observeExercises(),
                    supersets.observeSupersetsOn(source),
                    ::Triple,
                ),
                combine(
                    settings.unitSystem,
                    settings.weightIncrement(UnitSystem.METRIC),
                    settings.weightIncrement(UnitSystem.IMPERIAL),
                    ::Triple,
                ),
                combine(unticked, edits, ::Pair),
                editor,
                combine(combine(message, finished, copying, ::Triple), settings.trackEffort, ::Pair),
            ) {
                (sets, allExercises, sourceSupersets),
                (appSystem, metricStep, imperialStep),
                (untickedIds, editText),
                draft,
                (status, trackEffort),
                ->
                val (messageName, isFinished, isCopying) = status
                val changed = CopyEdits.decode(editText)
                val ticks = WorkoutTicks.of(sets, untickedIds.toSet())
                val dayExercises = exerciseList(sets, allExercises, appSystem, ticks, changed)
                CopyWorkoutUiState(
                    source = source,
                    target = target,
                    isLoading = false,
                    exercises = dayExercises,
                    sourceSupersets = sourceSupersets,
                    editor =
                        editorFor(draft, dayExercises) { units ->
                            if (units == UnitSystem.METRIC) metricStep else imperialStep
                        },
                    message = messageName?.let { name -> CopyMessage.entries.firstOrNull { it.name == name } },
                    isCopying = isCopying,
                    isFinished = isFinished,
                    showEffort = trackEffort,
                    tickedCount = ticks.tickedCount,
                    tickedPlannedCount = ticks.tickedPlannedCount,
                )
            }.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                CopyWorkoutUiState(source = source, target = target),
            )

        /** Ticks or unticks the set [setId]. */
        fun onSetTickChange(
            setId: Long,
            ticked: Boolean,
        ) {
            saveTicks(ticks().withSet(setId, ticked))
        }

        /** Ticks all sets of the exercise [exerciseId], or unticks them all when all are ticked. */
        fun onExerciseTickToggle(exerciseId: Long) = saveTicks(ticks().toggleExercise(exerciseId))

        private fun ticks() =
            WorkoutTicks.of(
                uiState.value.exercises.flatMap { exercise ->
                    exercise.sets.map { it.logged }
                },
                unticked.value.toSet(),
            )

        private fun saveTicks(ticks: WorkoutTicks) {
            savedState[UNTICKED] = ticks.unticked.toLongArray()
        }

        /** Opens the editor for the set [setId], filled with what its copy gets now. */
        fun onSetClick(setId: Long) {
            val set =
                uiState.value.exercises
                    .flatMap { it.sets }
                    .firstOrNull { it.logged.id == setId } ?: return
            setDraft(set.values)
            savedState[EDITOR_SET] = setId
        }

        /** The weight field changed to [weight], in the unit the editor shows. */
        fun onWeightChange(weight: Double) {
            val units = uiState.value.editor?.weightUnits ?: return
            val current = savedState.get<Double>(DRAFT_WEIGHT_KG) ?: 0.0
            savedState[DRAFT_WEIGHT_KG] = UnitConverter.storedAfterEdit(current, weight, units)
        }

        /** The reps field changed to [value]; reps are whole numbers. */
        fun onRepsChange(value: Double) {
            savedState[DRAFT_REPS] = value.roundToInt().coerceAtLeast(0)
        }

        /** The distance field changed to [distance], in the distance unit the editor shows. */
        fun onDistanceChange(distance: Double) {
            val current = savedState.get<Double>(DRAFT_DISTANCE_METRES) ?: 0.0
            savedState[DRAFT_DISTANCE_METRES] = DistanceConversion.storedAfterEdit(current, distance, draftUnit())
        }

        /** The distance unit changed to [unit]; the number in the field stays, it now means [unit]. */
        fun onDistanceUnitChange(unit: DistanceUnit) {
            val shown = DistanceConversion.toDisplay(savedState.get<Double>(DRAFT_DISTANCE_METRES) ?: 0.0, draftUnit())
            savedState[DRAFT_DISTANCE_UNIT] = unit.name
            savedState[DRAFT_DISTANCE_METRES] = DistanceConversion.toStoredMetres(shown, unit)
        }

        /** The time entry changed to [seconds]. */
        fun onDurationChange(seconds: Long) {
            savedState[DRAFT_DURATION_SECONDS] = seconds.coerceAtLeast(0)
        }

        /** "Done" in the editor: the copy of the set gets the editor's values; values equal to the logged ones drop the change. */
        fun onEditorDone() {
            val editing = uiState.value.editor ?: return
            if (!editing.canSave) return
            val set =
                uiState.value.exercises
                    .flatMap { it.sets }
                    .first { it.logged.id == editing.setId }
            val values = currentDraft().forType(editing.type)
            val changed = CopyEdits.decode(edits.value).toMutableMap()
            if (values == SetValues.of(set.logged).forType(editing.type)) {
                changed -= editing.setId
            } else {
                changed[editing.setId] = values
            }
            savedState[EDITS] = CopyEdits.encode(changed)
            closeEditor()
        }

        /** "As logged" in the editor: the copy of the set gets the logged values again. */
        fun onEditorReset() {
            val setId = savedState.get<Long>(EDITOR_SET) ?: return
            savedState[EDITS] = CopyEdits.encode(CopyEdits.decode(edits.value) - setId)
            closeEditor()
        }

        /** The editor was closed without keeping its values. */
        fun onEditorDismiss() = closeEditor()

        /**
         * "Copy": copies the ticked sets with their values to the target day, if the source day still is what the
         * screen shows. Then the screen closes; otherwise the message says why nothing was copied.
         */
        fun onCopyClick() {
            val state = uiState.value
            if (!state.canCopy) return
            val sets = state.exercises.flatMap { it.sets }
            val request =
                WorkoutCopyRequest(
                    source = source,
                    target = target,
                    seen = sets.map { it.logged },
                    picks = sets.filter { it.isTicked }.map { CopyPick(it.logged.id, it.values) },
                    // The supersets the screen read with these sets: a superset changed meanwhile refuses the copy.
                    seenSupersets = state.sourceSupersets,
                )
            copying.value = true
            viewModelScope.launch {
                try {
                    when (copyWorkout(request)) {
                        is WorkoutCopyResult.Copied -> {
                            savedState[FINISHED] = true
                        }

                        is WorkoutCopyResult.InvalidValues -> {
                            savedState[MESSAGE] = CopyMessage.INVALID.name
                        }

                        WorkoutCopyResult.SourceChanged, WorkoutCopyResult.NothingToCopy -> {
                            savedState[MESSAGE] = CopyMessage.SOURCE_CHANGED.name
                        }
                    }
                } finally {
                    copying.value = false
                }
            }
        }

        /** The message was shown. */
        fun onMessageShown() {
            savedState[MESSAGE] = null
        }

        private fun closeEditor() {
            savedState[EDITOR_SET] = NO_SET
        }

        private fun setDraft(values: SetValues) {
            savedState[DRAFT_WEIGHT_KG] = values.weightKg
            savedState[DRAFT_REPS] = values.reps
            savedState[DRAFT_DISTANCE_METRES] = values.distanceMetres
            savedState[DRAFT_DISTANCE_UNIT] = values.distanceUnit.name
            savedState[DRAFT_DURATION_SECONDS] = values.durationSeconds
        }

        private fun draftUnit(): DistanceUnit =
            DistanceUnit.valueOf(savedState.get<String>(DRAFT_DISTANCE_UNIT) ?: DistanceUnit.METRES.name)

        private fun currentDraft(): SetValues =
            SetValues(
                weightKg = savedState.get<Double>(DRAFT_WEIGHT_KG) ?: 0.0,
                reps = savedState.get<Int>(DRAFT_REPS) ?: 0,
                distanceMetres = savedState.get<Double>(DRAFT_DISTANCE_METRES) ?: 0.0,
                distanceUnit = draftUnit(),
                durationSeconds = savedState.get<Long>(DRAFT_DURATION_SECONDS) ?: 0,
            )

        private companion object {
            const val NO_SET = 0L
            const val UNTICKED = "copy_unticked_set_ids"
            const val EDITS = "copy_edits"
            const val EDITOR_SET = "copy_editor_set_id"
            const val DRAFT_WEIGHT_KG = "copy_draft_weight_kg"
            const val DRAFT_REPS = "copy_draft_reps"
            const val DRAFT_DISTANCE_METRES = "copy_draft_distance_m"
            const val DRAFT_DISTANCE_UNIT = "copy_draft_distance_unit"
            const val DRAFT_DURATION_SECONDS = "copy_draft_duration_s"
            const val MESSAGE = "copy_message"
            const val FINISHED = "copy_finished"
        }
    }

/** The set being edited ([NO_SET][CopyWorkoutViewModel] when none) and the editor's fields, in stored units. */
private data class Draft(
    val setId: Long,
    val values: SetValues,
)

/** The source day's sets per exercise in the day's order, each with its tick and the values its copy gets. */
private fun exerciseList(
    sets: List<WorkoutSet>,
    allExercises: List<Exercise>,
    appSystem: UnitSystem,
    ticks: WorkoutTicks,
    changed: Map<Long, SetValues>,
): List<CopyExerciseUi> {
    val byId = allExercises.associateBy { it.id }
    return WorkoutOrder
        .sort(sets)
        .groupBy { it.exerciseId }
        .mapNotNull { (exerciseId, exerciseSets) ->
            val exercise = byId[exerciseId] ?: return@mapNotNull null
            CopyExerciseUi(
                exerciseId = exerciseId,
                name = exercise.name,
                type = exercise.type,
                weightUnits = WeightUnitRules.resolve(exercise.weightUnit, appSystem),
                // A drop sits under its set with its number and is ticked with it (EFF-03).
                sets =
                    DropChains.numbered(exerciseSets).map { numbered ->
                        val set = numbered.set
                        val edit = changed[set.id]
                        CopySetUi(
                            number = numbered.number,
                            logged = set,
                            values = edit ?: SetValues.of(set),
                            isTicked = ticks.isTicked(set.id),
                            isChanged = edit != null,
                            isDrop = numbered.isDrop,
                        )
                    },
            )
        }
}

/** The open editor for [draft], or null when none is open or its set is no longer on the source day. */
private fun editorFor(
    draft: Draft,
    exercises: List<CopyExerciseUi>,
    increment: (UnitSystem) -> Double,
): CopySetEditorUi? {
    val exercise = exercises.firstOrNull { e -> e.sets.any { it.logged.id == draft.setId } } ?: return null
    val set = exercise.sets.first { it.logged.id == draft.setId }
    val stored = draft.values.forType(exercise.type)
    val error =
        SetValidation.validate(
            exercise.type,
            set.logged.copy(
                weightKg = stored.weightKg,
                reps = stored.reps,
                distanceMetres = stored.distanceMetres,
                durationSeconds = stored.durationSeconds,
            ),
        )
    return CopySetEditorUi(
        setId = draft.setId,
        number = set.number,
        exerciseName = exercise.name,
        type = exercise.type,
        weightUnits = exercise.weightUnits,
        weightIncrement = increment(exercise.weightUnits),
        weight = UnitConverter.toDisplayWeight(draft.values.weightKg, exercise.weightUnits),
        reps = draft.values.reps,
        distance = DistanceConversion.toDisplay(draft.values.distanceMetres, draft.values.distanceUnit),
        distanceUnit = draft.values.distanceUnit,
        durationSeconds = draft.values.durationSeconds,
        error = error,
    )
}
