package io.github.tobinstultiens.setsmith.feature.routines

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseIncrement
import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedPlanRules
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineLogReview
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineLogRules
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineSupersetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewExercise
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogResult
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSuperset
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineDayRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.LogPlannedRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ResolveRoutineDayUseCase
import io.github.tobinstultiens.setsmith.navigation.LogRoutineDayKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * The review "Log all" opens on a routine day (RTN-03), for the day selected on the home screen ([LogRoutineDayKey]).
 *
 * It starts with the routine day's exercises in order, each with its predefined sets resolved against the last
 * workout ([ResolveRoutineDayUseCase]), every set ticked ([RoutineLogReview.start]); the review is taken once, so a
 * change to the routine meanwhile does not undo ticks and edits. Sets and whole exercises are unticked and ticked
 * again, and a set's values are changed in an editor with the same fields as the predefined sets editor, in the
 * exercise's unit. A ticked set lacking a value ([RoutineLogRules.missing]) is shown as such and blocks saving.
 * "Log" adds the ticked sets in one write as planned sets (EFF-06, [LogPlannedRoutineDayUseCase]): they stand on the
 * day as grey rows and count once they are saved on the training screen; then the screen goes home on that day.
 *
 * The review, an open editor with what was typed in it, and a finished log are kept in the [SavedStateHandle], so they
 * survive rotation and the process being killed.
 */
@HiltViewModel(assistedFactory = LogRoutineDayViewModel.Factory::class)
class LogRoutineDayViewModel
    @AssistedInject
    constructor(
        @Assisted private val key: LogRoutineDayKey,
        days: RoutineDayRepository,
        routineSupersets: RoutineSupersetRepository,
        exercises: ExerciseRepository,
        settings: SettingsRepository,
        private val resolveDay: ResolveRoutineDayUseCase,
        private val logDay: LogPlannedRoutineDayUseCase,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private val date: LocalDate = LocalDate.parse(key.date)
        private val supersets: Flow<List<RoutineSuperset>> = routineSupersets.observeDaySupersets(key.dayId)
        private val allExercises: Flow<List<Exercise>> = exercises.observeExercises()
        private val saving = MutableStateFlow(false)
        private var job: Job? = null

        private data class Units(
            val appSystem: UnitSystem,
            val metricStep: Double,
            val imperialStep: Double,
            val trackEffort: Boolean,
        ) {
            fun step(system: UnitSystem) = if (system == UnitSystem.METRIC) metricStep else imperialStep
        }

        private val units: StateFlow<Units> =
            combine(
                settings.unitSystem,
                settings.weightIncrement(UnitSystem.METRIC),
                settings.weightIncrement(UnitSystem.IMPERIAL),
                settings.trackEffort,
                ::Units,
            ).stateIn(viewModelScope, SharingStarted.Eagerly, Units(UnitSystem.Default, 0.0, 0.0, false))

        private data class Flags(
            val editor: String?,
            val editorValues: String?,
            val logged: Boolean,
            val nothingLogged: Boolean,
            val busy: Boolean,
            val failed: Boolean,
        )

        private val flags: Flow<Flags> =
            combine(
                savedState.getStateFlow<String?>(KEY_EDITOR, null),
                savedState.getStateFlow<String?>(KEY_EDITOR_VALUES, null),
                savedState.getStateFlow(KEY_LOGGED, false),
                savedState.getStateFlow(KEY_NOTHING_LOGGED, false),
                combine(saving, savedState.getStateFlow(KEY_DONE, false), savedState.getStateFlow(KEY_FAILED, false)) {
                    saving,
                    done,
                    failed,
                    ->
                    // Saving, or done: a review that was logged is not logged again.
                    (saving || done) to failed
                },
            ) { editor, editorValues, logged, nothingLogged, (busy, failed) ->
                Flags(editor, editorValues, logged, nothingLogged, busy, failed)
            }

        private val review: StateFlow<String?> = savedState.getStateFlow(KEY_REVIEW, null)

        val uiState: StateFlow<LogRoutineDayUiState> =
            combine(
                review,
                allExercises,
                combine(supersets, days.observeDay(key.dayId).map { it?.name.orEmpty() }, ::Pair),
                units,
                flags,
            ) { text, all, (supersetList, dayName), units, flags ->
                if (text == null) return@combine LogRoutineDayUiState(date = date, dayName = dayName)
                val list = LogReviewCodec.decode(text)
                val byId = all.associateBy { it.id }
                val typeOf = { id: Long -> byId[id]?.type }
                // Exercises deleted since the review opened are not shown and not logged.
                val present = list.filter { it.exerciseId in byId }
                val missing = RoutineLogRules.missing(list, typeOf)
                val shown =
                    list.mapIndexedNotNull { index, exercise ->
                        byId[exercise.exerciseId]?.let { exerciseUi(index, exercise, it, units, missing, supersetList) }
                    }
                LogRoutineDayUiState(
                    isLoading = false,
                    date = date,
                    dayName = dayName,
                    exercises = shown,
                    tickedCount = RoutineLogReview.tickedCount(present),
                    hasMissing = missing.isNotEmpty(),
                    canSave = RoutineLogRules.canSave(present, typeOf) && !flags.busy,
                    isSaving = flags.busy,
                    editor = editorUi(flags, shown, units, byId),
                    isLogged = flags.logged,
                    nothingLogged = flags.nothingLogged,
                    saveFailed = flags.failed,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LogRoutineDayUiState(date = date))

        init {
            // The review is taken once: not again after rotation or the app being killed.
            if (savedState.get<String>(KEY_REVIEW) == null) {
                viewModelScope.launch {
                    val start = RoutineLogReview.start(resolveDay(key.dayId, date))
                    if (savedState.get<String>(KEY_REVIEW) ==
                        null
                    ) {
                        savedState[KEY_REVIEW] = LogReviewCodec.encode(start)
                    }
                }
            }
        }

        private fun exerciseUi(
            index: Int,
            exercise: LogReviewExercise,
            details: Exercise,
            units: Units,
            missing: Map<Int, List<Int>>,
            supersetList: List<RoutineSuperset>,
        ): LogExerciseUi {
            val missingSets = missing[index].orEmpty()
            return LogExerciseUi(
                index = index,
                routineExerciseId = exercise.routineExerciseId,
                exerciseId = exercise.exerciseId,
                name = details.name,
                type = details.type,
                weightUnits = WeightUnitRules.resolve(details.weightUnit, units.appSystem),
                sets =
                    exercise.sets.mapIndexed { setIndex, set ->
                        LogSetUi(
                            setIndex,
                            set.values,
                            set.isTicked,
                            setIndex in missingSets,
                            PredefinedPlanRules.summary(
                                set.values,
                                set.plan.range,
                                set.plan.effort,
                                set.drops,
                                details.type,
                                units.trackEffort,
                            ),
                        )
                    },
                superset = RoutineSupersetRules.supersetOf(supersetList, exercise.routineExerciseId)?.label(),
            )
        }

        private fun editorUi(
            flags: Flags,
            shown: List<LogExerciseUi>,
            units: Units,
            byId: Map<Long, Exercise>,
        ): LogSetEditorUi? {
            val place = editorPlace(flags.editor)
            val values = flags.editorValues?.let(LogReviewCodec::decodeValues)
            // Gone (the exercise was deleted meanwhile, or the set): the editor shows nothing.
            val exercise =
                place?.let { (exerciseIndex, setIndex) ->
                    shown.firstOrNull { it.index == exerciseIndex && setIndex in it.sets.indices }
                }
            if (place == null || values == null || exercise == null) return null
            val details = byId.getValue(exercise.exerciseId)
            return LogSetEditorUi(
                exerciseIndex = place.first,
                setIndex = place.second,
                exerciseName = exercise.name,
                type = exercise.type,
                weightUnits = exercise.weightUnits,
                weightIncrement =
                    ExerciseIncrement.resolve(
                        details.weightIncrementKg,
                        exercise.weightUnits,
                        units.step(exercise.weightUnits),
                    ),
                entry = SetEntryEdits.shown(values, exercise.weightUnits),
                isMissing = RoutineLogRules.isMissing(values, exercise.type),
            )
        }

        private val current: List<LogReviewExercise>
            get() = savedState.get<String>(KEY_REVIEW)?.let(LogReviewCodec::decode).orEmpty()

        private fun change(block: (List<LogReviewExercise>) -> List<LogReviewExercise>) {
            val text = savedState.get<String>(KEY_REVIEW) ?: return
            if (saving.value || savedState.get<Boolean>(KEY_DONE) == true) return
            savedState[KEY_FAILED] = false
            savedState[KEY_REVIEW] = LogReviewCodec.encode(block(LogReviewCodec.decode(text)))
        }

        /** Ticks or unticks every set of the exercise at [exerciseIndex]. */
        fun onExerciseTickChange(
            exerciseIndex: Int,
            ticked: Boolean,
        ) = change { RoutineLogReview.withExerciseTicked(it, exerciseIndex, ticked) }

        /** Ticks or unticks one set. */
        fun onSetTickChange(
            exerciseIndex: Int,
            setIndex: Int,
            ticked: Boolean,
        ) = change { RoutineLogReview.withSetTicked(it, exerciseIndex, setIndex, ticked) }

        /** Opens the editor of the set [setIndex] of the exercise at [exerciseIndex] with its values. */
        fun onSetClick(
            exerciseIndex: Int,
            setIndex: Int,
        ) {
            if (saving.value) return
            val set = current.getOrNull(exerciseIndex)?.sets?.getOrNull(setIndex) ?: return
            savedState[KEY_EDITOR_VALUES] = LogReviewCodec.encodeValues(set.values)
            savedState[KEY_EDITOR] = "$exerciseIndex,$setIndex"
        }

        fun onWeightChange(weight: Double?) {
            val system = uiState.value.editor?.weightUnits ?: return
            editDraft { SetEntryEdits.weight(it, weight, system) }
        }

        fun onRepsChange(reps: Double?) = editDraft { SetEntryEdits.reps(it, reps) }

        fun onDistanceChange(distance: Double?) = editDraft { SetEntryEdits.distance(it, distance) }

        fun onDistanceUnitChange(unit: DistanceUnit) = editDraft { SetEntryEdits.distanceUnit(it, unit) }

        fun onDurationChange(seconds: Long?) = editDraft { SetEntryEdits.duration(it, seconds) }

        /** "Done": the set gets the values the editor shows, only those of its exercise's type; its tick stays. */
        fun onEditorDone() {
            val (exerciseIndex, setIndex) = editorPlace(savedState[KEY_EDITOR]) ?: return
            val values = savedState.get<String>(KEY_EDITOR_VALUES)?.let(LogReviewCodec::decodeValues) ?: return
            val type =
                uiState.value.exercises
                    .firstOrNull { it.index == exerciseIndex }
                    ?.type
            onEditorDismiss()
            if (type != null) change { RoutineLogReview.withSetValues(it, exerciseIndex, setIndex, values, type) }
        }

        fun onEditorDismiss() {
            savedState[KEY_EDITOR] = null
            savedState[KEY_EDITOR_VALUES] = null
        }

        /**
         * "Log": adds the ticked sets to the day in one write; nothing while a ticked set lacks a value. A write that
         * fails changes nothing (one transaction): the review stays open as it was and says so ([KEY_FAILED]).
         */
        fun onSave() {
            if (job?.isActive == true || savedState.get<Boolean>(KEY_DONE) == true) return
            val review = current
            job =
                viewModelScope.launch {
                    saving.value = true
                    savedState[KEY_FAILED] = false
                    try {
                        when (logDay(date, review, supersets.first())) {
                            is RoutineLogResult.Logged -> {
                                savedState[KEY_DONE] = true
                                savedState[KEY_LOGGED] = true
                            }

                            RoutineLogResult.NothingToLog -> {
                                savedState[KEY_NOTHING_LOGGED] = true
                            }

                            // Shown already: the sets lacking a value are highlighted and saving is off.
                            RoutineLogResult.MissingValues -> {
                                Unit
                            }
                        }
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (_: RuntimeException) {
                        // The storage refused the write (a broken constraint, a full disk): nothing was written.
                        savedState[KEY_FAILED] = true
                    } finally {
                        saving.value = false
                    }
                }
        }

        /** The screen went home after the log. */
        fun onLoggedShown() {
            savedState[KEY_LOGGED] = false
        }

        fun onNothingLoggedShown() {
            savedState[KEY_NOTHING_LOGGED] = false
        }

        private fun editDraft(change: (PredefinedSetValues) -> PredefinedSetValues) {
            val values = savedState.get<String>(KEY_EDITOR_VALUES)?.let(LogReviewCodec::decodeValues) ?: return
            savedState[KEY_EDITOR_VALUES] = LogReviewCodec.encodeValues(change(values))
        }

        private fun editorPlace(text: String?): Pair<Int, Int>? {
            val parts = text?.split(",")?.mapNotNull { it.toIntOrNull() } ?: return null
            return if (parts.size == 2) parts[0] to parts[1] else null
        }

        @AssistedFactory
        interface Factory {
            fun create(key: LogRoutineDayKey): LogRoutineDayViewModel
        }

        private companion object {
            const val KEY_REVIEW = "review"
            const val KEY_EDITOR = "editor"
            const val KEY_EDITOR_VALUES = "editorValues"
            const val KEY_LOGGED = "logged"
            const val KEY_DONE = "done"
            const val KEY_NOTHING_LOGGED = "nothingLogged"
            const val KEY_FAILED = "failed"
        }
    }
