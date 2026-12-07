package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.CommentText
import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress
import io.github.tobinstultiens.setsmith.core.domain.calc.DistanceConversion
import io.github.tobinstultiens.setsmith.core.domain.calc.DropChains
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseIncrement
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseLink
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseProgress
import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.calc.PlannedDropChains
import io.github.tobinstultiens.setsmith.core.domain.calc.PlannedSets
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCompletion
import io.github.tobinstultiens.setsmith.core.domain.calc.SetValidation
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetJump
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.model.AddDropResult
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.DropAmount
import io.github.tobinstultiens.setsmith.core.domain.model.DropSteps
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.EffortEdit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.RestTrigger
import io.github.tobinstultiens.setsmith.core.domain.model.SetDoneResult
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.SupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddDropUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CompleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FinishPlannedDropsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.MarkPlannedSetDoneUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReorderSetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.dropWeightRule
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import io.github.tobinstultiens.setsmith.shared.SupersetLabel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Drives the training screen of one exercise on one day. Every change to the sets is written at once; the
 * typed-but-unsaved field values and the selected set are kept in [SavedStateHandle] so they survive rotation
 * and the app being killed, as are whether the delete dialog is open and which set's comment dialog is open with
 * the text typed in it, and whether the sets are being reordered. Weights are held in kilograms and distances in
 * metres and converted for the fields, so a unit switch never changes what was typed. The effort row's choice (EFF-02)
 * is kept the same way; it belongs to one set, so it is cleared once that set is saved, updated or deleted, by Clear,
 * and when a selected set is deselected, and selecting a set shows that set's effort.
 *
 * Drop (EFF-03, [TrainingDrops]) opens the pop-up for the set a drop would follow ([DropChains.dropParentFor]); a step
 * fills the weight by the drop weight rule, empties the other fields and puts the form in its drop state, which keeps
 * the form as it was so "Not a drop" and Clear can restore it. Saving a drop adds it under its set
 * (`AddDropUseCase`, which restarts the rest timer like any saved set) and jumps to the next member of a superset like
 * any saved set.
 *
 * Planned sets (EFF-06, [TrainingPlanned]): while the exercise has a planned set left and no set is selected by hand,
 * the form stands on the next one by itself, with its values in the fields; Save stores the form's values (and the
 * chosen effort) and makes that set done (`MarkPlannedSetDoneUseCase`, which rebuilds the record marks and lets the
 * workout timer and rest timer react as to any saved set), then the form goes on to the next planned set, or adds sets
 * once none is left. A planned set tapped by hand puts the form on that one (Save, Drop disabled, Delete); letting go
 * of a selected set puts the form back on the planned set it stood on.
 *
 * Planned drops (EFF-04): after a planned set with planned drops is saved (or ticked), the form stands on its first
 * planned drop in the drop state, its weight the one the domain recalculated from the weight just saved
 * ([PlannedDropChains.nextPlannedDrop]); "Save drop" makes it done and goes on to the next. Meanwhile the rest timer and the
 * superset jump wait ([TrainingDrops.held]); they follow once the last planned drop is saved or the state is left
 * ("Not a drop", Clear, a set selected, Drop) through `FinishPlannedDropsUseCase`. The drops left stay planned.
 *
 * "Suggest the next weight" (EFF-05, [withSuggestion]): the state carries the weight the domain suggests for the set
 * the form is for while it differs from the form's weight; the chip puts it in the form like a typed weight
 * ([onWeightChange]), and nothing is stored until Save or Update.
 *
 * The order of the sets (Track tab) and of the day's exercises (the "Exercises" panel) is changed here (LOG-07): each
 * drop or TalkBack move is one write, and the writes are made one after the other, each against the order stored
 * when it runs, so quick moves never undo each other.
 */
@HiltViewModel(assistedFactory = TrainingViewModel.Factory::class)
class TrainingViewModel
    @AssistedInject
    constructor(
        @Assisted key: TrainingKey,
        private val savedState: SavedStateHandle,
        private val settings: SettingsRepository,
        private val workouts: WorkoutRepository,
        private val exercises: ExerciseRepository,
        private val getInitialValues: GetInitialSetValuesUseCase,
        private val saveSet: SaveSetUseCase,
        private val updateSet: UpdateSetUseCase,
        private val deleteSet: DeleteSetUseCase,
        private val reorderSets: ReorderSetsUseCase,
        private val supersets: SupersetRepository,
        // Ticks go through the use case that may also stop the workout timer (LOG-10) and start the rest timer (TLS-01).
        private val completeSet: CompleteSetUseCase,
        restTimerTools: RestTimerTools,
        private val addDrop: AddDropUseCase,
        private val markDone: MarkPlannedSetDoneUseCase,
        private val finishPlannedDrops: FinishPlannedDropsUseCase,
        history: ExerciseHistoryRepository,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(key: TrainingKey): TrainingViewModel
        }

        private val exerciseId = key.exerciseId
        private val date = LocalDate.parse(key.date)

        // Null until the fields have been pre-filled (or restored).
        private val weightKg = savedState.getStateFlow<Double?>(KEY_WEIGHT_KG, null)
        private val reps = savedState.getStateFlow<Int?>(KEY_REPS, null)
        private val distanceMetres = savedState.getStateFlow(KEY_DISTANCE_METRES, 0.0)
        private val distanceUnitName = savedState.getStateFlow(KEY_DISTANCE_UNIT, DistanceUnit.METRES.name)
        private val durationSeconds = savedState.getStateFlow(KEY_DURATION_SECONDS, 0L)
        private val selectedSetId = savedState.getStateFlow<Long?>(KEY_SELECTED_SET, null)

        // The effort row's choice as its number, or null for none (EFF-02).
        private val effortValue = savedState.getStateFlow<Int?>(KEY_EFFORT, null)
        private val isConfirmingDelete = savedState.getStateFlow(KEY_CONFIRMING_DELETE, false)
        private val commentSetId = savedState.getStateFlow<Long?>(KEY_COMMENT_SET, null)
        private val commentDraft = savedState.getStateFlow(KEY_COMMENT_DRAFT, "")

        // The exercise offered after the last set was ticked, until the question is answered; kept across rotation.
        private val offeredExerciseId = savedState.getStateFlow<Long?>(KEY_OFFERED_EXERCISE, null)

        // Whether the "New personal record" notice is waiting to be shown; cleared by onRecordNoticeShown.
        private val recordNotice = savedState.getStateFlow(KEY_RECORD_NOTICE, false)

        // The exercise whose record the notice is about when a superset jump (LOG-11) brought it here, else null.
        private val recordNoticeFor = savedState.getStateFlow<Long?>(KEY_RECORD_NOTICE_FOR, null)

        // The member of the superset to show after a new set was saved, with whether a record notice goes with it:
        // [exercise id, 1 or 0]. Cleared by onJumpDone before the screen switches, so it happens once per save.
        private val jump = savedState.getStateFlow<LongArray?>(KEY_JUMP, null)

        // One order write at a time, so each one reads the order the previous one stored.
        private val orderWrites = Mutex()

        // The notes panel (EXR-03): open only through the notes action, its edit kept across rotation.
        private val notesPanel = TrainingNotesPanel(exerciseId, savedState, exercises, viewModelScope)

        // The Drop button's pop-up and the drop state of the form (EFF-03).
        private val drops = TrainingDrops(savedState)

        // The planned set the form stands on by itself (EFF-06).
        private val planned = TrainingPlanned(savedState)

        /** The rest timer's action, panel and permission question (TLS-01); the Route binds its callbacks. */
        internal val restTimer =
            TrainingRestTimer(exerciseId, savedState, restTimerTools, settings, exercises, viewModelScope)

        // The unit this exercise's weights are shown and entered in: its own setting resolved against the app's.
        private val unitSystem =
            combine(exercises.observeExercises(), settings.unitSystem) { all, appSystem ->
                val setting = all.firstOrNull { it.id == exerciseId }?.weightUnit ?: ExerciseWeightUnit.APP_DEFAULT
                WeightUnitRules.resolve(setting, appSystem)
            }.stateIn(viewModelScope, SharingStarted.Eagerly, UnitSystem.Default)

        init {
            // A record notice brought along by a superset jump is shown here once, not again after rotation or restore.
            if (key.recordNoticeExerciseId != null && savedState.get<Boolean>(KEY_CARRIED_NOTICE_TAKEN) != true) {
                savedState[KEY_CARRIED_NOTICE_TAKEN] = true
                savedState[KEY_RECORD_NOTICE_FOR] = key.recordNoticeExerciseId
                savedState[KEY_RECORD_NOTICE] = true
            }
            if (savedState.get<Double>(KEY_WEIGHT_KG) == null) {
                viewModelScope.launch {
                    val initial = getInitialValues(exerciseId, date, settings.unitSystem.first())
                    // Do not overwrite what the user managed to type meanwhile.
                    if (savedState.get<Double>(KEY_WEIGHT_KG) == null) setFields(initial)
                    key.selectedSetId?.let { onEditSet(it) }
                }
            }
            // The form follows the plan: on the next planned set whenever nothing is selected by hand (EFF-06).
            viewModelScope.launch {
                workouts.observeSetsOn(date, exerciseId).collect { followPlan(it, reload = false) }
            }
        }

        @OptIn(ExperimentalCoroutinesApi::class)
        val uiState: StateFlow<TrainingUiState> =
            combine(
                combine(exercises.observeExercises(), workouts.observeSetsOn(date, exerciseId), ::Pair),
                combine(
                    unitSystem,
                    unitSystem.flatMapLatest { settings.weightIncrement(it) },
                    settings.keepScreenOn,
                    ::Triple,
                ),
                combine(
                    settings.markSetsComplete,
                    workouts.observeSetsOn(date),
                    offeredExerciseId,
                    supersets.observeSupersetsOn(date),
                    ::Completion,
                ),
                combine(
                    combine(weightKg, reps, distanceMetres, distanceUnitName, durationSeconds, ::Entry),
                    combine(
                        selectedSetId,
                        isConfirmingDelete,
                        commentSetId,
                        commentDraft,
                        planned.standingId,
                        ::Selection,
                    ),
                    combine(settings.trackEffort, effortValue, ::Pair),
                    combine(drops.state, settings.dropSteps, ::Pair),
                    ::FormInputs,
                ),
                combine(
                    combine(settings.trackPersonalRecords, recordNotice, ::Pair),
                    notesPanel.state,
                    combine(jump, recordNoticeFor, ::Pair),
                    restTimer.state,
                    suggestionInputs(exerciseId, date, settings, history),
                    ::Panels,
                ),
            ) {
                (allExercises, sets),
                (units, appIncrement, keepScreenOn),
                completion,
                form,
                panels,
                ->
                val (trackRecords, notice) = panels.display
                val (jumpTo, noticeFor) = panels.jump
                val exercise = allExercises.firstOrNull { it.id == exerciseId }
                stateFor(
                    exercise,
                    date,
                    sets,
                    // The exercise's own increment, else the app's for its unit (EXR-03).
                    WeightScale(units, ExerciseIncrement.resolve(exercise?.weightIncrementKg, units, appIncrement)),
                    form,
                ).copy(
                    keepScreenOn = keepScreenOn,
                    showEffort = form.effortRow.first,
                    effort = Effort.ofStored(form.effortRow.second),
                    showRecords = trackRecords,
                    recordNotice = notice && trackRecords,
                    exerciseNotes = exercise?.notes.orEmpty(),
                    exerciseLink = exercise?.link.orEmpty(),
                    canOpenExerciseLink = ExerciseLink.canOpen(exercise?.link.orEmpty()),
                    notesPanel = panels.notesPanel,
                    restTimer = panels.restTimer,
                    jump = jumpTo?.let { SupersetJumpUi(exerciseId = it[0], carriesRecordNotice = it[1] == 1L) },
                    recordNoticeExerciseName =
                        noticeFor?.takeIf { it != exerciseId }?.let { id ->
                            allExercises.firstOrNull { it.id == id }?.name
                        },
                ).withCompletion(completionState(exercise, completion, allExercises))
                    .withSuggestion(exercise, appIncrement, panels.suggestion)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrainingUiState())

        private val currentUnit: DistanceUnit get() = DistanceUnit.valueOf(distanceUnitName.value)

        private val currentValues: SetValues
            get() =
                SetValues(
                    weightKg = weightKg.value ?: 0.0,
                    reps = reps.value ?: 0,
                    distanceMetres = distanceMetres.value,
                    distanceUnit = currentUnit,
                    durationSeconds = durationSeconds.value,
                )

        private fun setFields(values: SetValues) {
            savedState[KEY_WEIGHT_KG] = values.weightKg
            savedState[KEY_REPS] = values.reps
            savedState[KEY_DISTANCE_METRES] = values.distanceMetres
            savedState[KEY_DISTANCE_UNIT] = values.distanceUnit.name
            savedState[KEY_DURATION_SECONDS] = values.durationSeconds
        }

        /** The weight field changed to [weight], in the unit the screen shows. */
        fun onWeightChange(weight: Double) {
            savedState[KEY_WEIGHT_KG] =
                UnitConverter.storedAfterEdit(weightKg.value ?: 0.0, weight, unitSystem.value)
        }

        /** The reps field changed to [value]; reps are whole numbers. */
        fun onRepsChange(value: Double) {
            savedState[KEY_REPS] = value.roundToInt().coerceAtLeast(0)
        }

        /** The distance field changed to [distance], in the distance unit the screen shows. */
        fun onDistanceChange(distance: Double) {
            savedState[KEY_DISTANCE_METRES] =
                DistanceConversion.storedAfterEdit(distanceMetres.value, distance, currentUnit)
        }

        /** The distance unit changed to [unit]; the number in the field stays, it now means [unit]. */
        fun onDistanceUnitChange(unit: DistanceUnit) {
            val shown = DistanceConversion.toDisplay(distanceMetres.value, currentUnit)
            savedState[KEY_DISTANCE_UNIT] = unit.name
            savedState[KEY_DISTANCE_METRES] = DistanceConversion.toStoredMetres(shown, unit)
        }

        /**
         * A choice of the effort row was tapped (EFF-02): [effort] is the new choice, or null when the chosen one was
         * tapped again, which clears it.
         */
        fun onEffortSelect(effort: Effort?) {
            savedState[KEY_EFFORT] = effort?.value
        }

        /** The time entry changed to [seconds]. */
        fun onDurationChange(seconds: Long) {
            savedState[KEY_DURATION_SECONDS] = seconds.coerceAtLeast(0)
        }

        /**
         * Adds the field values as a new set after the day's sets; the fields keep their values. The chosen effort
         * (EFF-02) is stored with it while "Track effort" is on, and the effort row is cleared for the next set. When
         * the exercise is in a superset with "Jump between exercises" on (LOG-11), the screen then shows the next
         * member ([SupersetJump]); a record notice goes along to it, so it is still seen.
         */
        fun onSaveClick() {
            drops.plannedDropId?.let { dropId -> return savePlannedDrop(dropId) }
            drops.parentId?.let { parentId -> return saveDrop(parentId) }
            val values = currentValues
            val chosen = Effort.ofStored(effortValue.value)
            val selected = selectedSetId.value
            viewModelScope.launch {
                val exercise = exercises.getExercise(exerciseId) ?: return@launch
                val trackEffort = settings.trackEffort.first()
                // A planned set selected by hand, else the one the form stands on by itself (EFF-06).
                val sets = workouts.observeSetsOn(date, exerciseId).first()
                val target =
                    if (selected !=
                        null
                    ) {
                        sets.firstOrNull { it.id == selected && it.isPlanned }
                    } else {
                        planned.target(sets)
                    }
                if (target != null) {
                    val effortEdit = if (trackEffort) EffortEdit.To(chosen) else EffortEdit.Keep
                    return@launch saveAsDone(exercise, target.id, values, effortEdit)
                }
                val effort = chosen.takeIf { trackEffort }
                val result = saveSet(exercise, date, values, effort = effort)
                if (result is SaveSetResult.Saved) clearEffort()
                val next =
                    (result as? SaveSetResult.Saved)?.let {
                        SupersetJump.next(supersets.observeSupersetsOn(date).first(), exerciseId)
                    }
                if (next == null) {
                    noteNewRecord(result)
                } else {
                    // One write, so the screen never sees the notice without the jump it travels with.
                    savedState[KEY_JUMP] = longArrayOf(next, if (isNotedRecord(result)) 1L else 0L)
                }
            }
        }

        /**
         * Save on a planned set (EFF-06): the form's [values] and [effort] are stored on the set [setId] and it is made
         * done; the form then goes on to the next planned set (or keeps the values to add sets when none is left), and
         * the record notice and the superset jump follow as after any saved set.
         */
        private suspend fun saveAsDone(
            exercise: Exercise,
            setId: Long,
            values: SetValues,
            effort: EffortEdit,
        ) {
            savedState[KEY_SELECTED_SET] = null
            planned.saving(setId)
            // Its planned drops come next (EFF-04): the rest timer waits for them.
            val hold = PlannedDropChains.hasPlannedDrops(workouts.observeSetsOn(date, exerciseId).first(), setId)
            val result = markDone(exercise, setId, values, effort, holdRest = hold)
            if (result !is SetDoneResult.Done) {
                followPlan(workouts.observeSetsOn(date, exerciseId).first(), reload = false)
                return
            }
            clearEffort()
            val isRecord = result.set.isPersonalRecord && settings.trackPersonalRecords.first()
            if (hold && enterPlannedDrop(setId, HeldFollowUps(setId, RestTrigger.SET_SAVED, isRecord))) return
            followPlan(workouts.observeSetsOn(date, exerciseId).first(), reload = false)
            jumpOrNotice(isRecord)
        }

        /**
         * Puts the form on the next planned drop of the chain of [setId] (EFF-04) in the drop state, with [held]
         * waiting; false when none is left.
         */
        private suspend fun enterPlannedDrop(
            setId: Long,
            held: HeldFollowUps,
        ): Boolean {
            val sets = workouts.observeSetsOn(date, exerciseId).first()
            val drop = PlannedDropChains.nextPlannedDrop(sets, setId)
            val parentId = drop?.parentSetId ?: return false
            savedState[KEY_SELECTED_SET] = null
            drops.enterPlanned(parentId, drop.id, drop.dropPercent, drop.weightKg, held)
            setFields(SetValues.Empty.copy(weightKg = drop.weightKg, distanceUnit = currentUnit))
            clearEffort()
            return true
        }

        /**
         * "Save drop" on a planned drop (EFF-04): stores the form's values on it and makes it done, then goes on to the
         * next planned drop of the set, or lets the held rest timer and superset jump go after the last one.
         */
        private fun savePlannedDrop(dropId: Long) {
            val values = currentValues
            val held = drops.held
            val parentId = drops.parentId
            viewModelScope.launch {
                val exercise = exercises.getExercise(exerciseId) ?: return@launch
                val result = markDone(exercise, dropId, values, EffortEdit.Keep, holdRest = true)
                // Values the exercise does not allow keep the drop state, as a refused set keeps the form.
                if (result !is SetDoneResult.Done) return@launch
                val waiting = (held ?: HeldFollowUps(dropId, RestTrigger.SET_SAVED, false)).copy(setId = dropId)
                if (enterPlannedDrop(dropId, waiting)) return@launch
                drops.leavePlanned()
                release(waiting)
                afterPlannedDrops(parentId)
            }
        }

        /**
         * The form after the planned drops' state of the set [parentId] ended (EFF-04): on the next planned set, else
         * back on the values of that set, as after a drop the form goes back to what it was before (EFF-03).
         */
        private suspend fun afterPlannedDrops(parentId: Long?) {
            val sets = workouts.observeSetsOn(date, exerciseId).first()
            followPlan(sets, reload = true)
            if (planned.target(sets) != null) return
            sets.firstOrNull { it.id == parentId }?.let { setFields(SetValues.of(it)) }
            clearEffort()
        }

        /** Lets go what waited for the planned drops (EFF-04): the rest timer, then the jump or the record notice. */
        private suspend fun release(held: HeldFollowUps) {
            finishPlannedDrops(held.setId, held.trigger)
            if (held.trigger == RestTrigger.SET_SAVED) jumpOrNotice(held.isRecord)
        }

        /**
         * Leaves the drop state (EFF-03), or the planned drops' state (EFF-04), whose held rest timer and jump then go.
         * Returns the form as it was before Drop (null for planned drops and outside the drop state).
         */
        private fun leaveDropState(): FormSnapshot? {
            if (drops.plannedDropId == null) return drops.leave()
            drops.leavePlanned()?.let { held -> viewModelScope.launch { release(held) } }
            return null
        }

        /**
         * The screen is left (EFF-04): if the form stood on planned drops, the rest timer they held back goes as if
         * "Not a drop" was tapped; the superset jump is not needed any more, the user has left.
         */
        override fun onCleared() {
            drops.leavePlanned()?.let { finishPlannedDrops.afterLeaving(it.setId, it.trigger) }
            super.onCleared()
        }

        /** The superset jump after a saved set, with its record notice, else the notice alone ([isRecord]). */
        private suspend fun jumpOrNotice(isRecord: Boolean) {
            val next = SupersetJump.next(supersets.observeSupersetsOn(date).first(), exerciseId)
            if (next != null) {
                savedState[KEY_JUMP] = longArrayOf(next, if (isRecord) 1L else 0L)
            } else if (isRecord) {
                savedState[KEY_RECORD_NOTICE_FOR] = null
                savedState[KEY_RECORD_NOTICE] = true
            }
        }

        /**
         * Puts the form on the planned set it is to stand on in [sets] (the exercise's sets of the day), filling the
         * fields with its values when it is another set than before or with [reload]; does nothing while a set is
         * selected by hand or the form is a drop.
         */
        private fun followPlan(
            sets: List<WorkoutSet>,
            reload: Boolean,
        ) {
            if (selectedSetId.value != null || drops.parentId != null) return
            val target = planned.target(sets)
            if (planned.standOn(target, reload) && target != null) {
                setFields(SetValues.of(target))
                clearEffort()
            }
        }

        /** A selected set was let go of: the form goes back to the planned set it stood on, if any is left. */
        private suspend fun backToPlan() = followPlan(workouts.observeSetsOn(date, exerciseId).first(), reload = true)

        /**
         * "Save drop": adds the field values as a drop under [parentId], after its drops, with the step's percentage
         * while the weight is the one the step gave, else with the typed weight (EFF-03). The form then goes back to
         * what it was before Drop, without a selected set; a drop never is a record, and the superset jump follows as
         * after any saved set.
         */
        private fun saveDrop(parentId: Long) {
            val values = currentValues
            val percent = drops.percent
            val amount =
                if (percent != null && values.weightKg == drops.ruleWeightKg) {
                    DropAmount.Percent(percent)
                } else {
                    DropAmount.Weight(values.weightKg)
                }
            viewModelScope.launch {
                val exercise = exercises.getExercise(exerciseId) ?: return@launch
                val result = addDrop(exercise, parentId, amount, values)
                // Values the exercise does not allow keep the drop state, as a refused set keeps the form.
                if (result is AddDropResult.Invalid) return@launch
                drops.leave()?.let { restore(it.copy(effort = null, selectedSetId = null)) }
                if (result is AddDropResult.Added) {
                    SupersetJump.next(supersets.observeSupersetsOn(date).first(), exerciseId)?.let { next ->
                        savedState[KEY_JUMP] = longArrayOf(next, 0L)
                    }
                }
            }
        }

        /**
         * Drop was tapped: opens the pop-up for the set a drop would follow (EFF-03): in the drop state the same set,
         * else the selected set (or its set when it is a drop), else the day's last set. Nothing happens without one.
         */
        fun onDropClick() {
            viewModelScope.launch {
                val sets = workouts.observeSetsOn(date, exerciseId).first()
                val parent =
                    drops.parentId?.let { id -> sets.firstOrNull { it.id == id } }
                        ?: DropChains.dropParentFor(sets.firstOrNull { it.id == selectedSetId.value }, sets)
                if (parent != null && !parent.isPlanned && !parent.isDrop) drops.openSheet(parent.id)
            }
        }

        /** The pop-up was closed with Cancel or Back; the form stays as it was. */
        fun onDropDismiss() = drops.closeSheet()

        /**
         * A step of the pop-up was chosen: the weight is [percent] of the set's by the drop weight rule, the other
         * fields and the effort row are emptied, no set is selected, and the form is in its drop state.
         */
        fun onDropStepSelect(percent: Int) {
            val parentId = drops.sheetParentId ?: return
            // A drop chosen by hand leaves the planned drops (EFF-04).
            if (drops.plannedDropId != null) leaveDropState()
            val before = FormSnapshot(currentValues, effortValue.value, selectedSetId.value)
            viewModelScope.launch {
                val exercise = exercises.getExercise(exerciseId) ?: return@launch
                val parent = workouts.getSet(parentId)
                if (parent == null || parent.isDrop) return@launch drops.closeSheet()
                val kg = settings.dropWeightRule(exercise).kilograms(parent.weightKg, percent)
                drops.enter(parent.id, percent, kg, before)
                setFields(SetValues.Empty.copy(weightKg = kg, distanceUnit = currentUnit))
                clearEffort()
                savedState[KEY_SELECTED_SET] = null
            }
        }

        /**
         * "Not a drop": leaves the drop state and puts the form back as it was before Drop. On a planned drop (EFF-04)
         * the drops left stay planned, the held rest timer and jump go, and the form goes on to the next planned set.
         */
        fun onNotADropClick() {
            if (drops.plannedDropId != null) {
                val parentId = drops.parentId
                leaveDropState()
                viewModelScope.launch { afterPlannedDrops(parentId) }
                return
            }
            drops.leave()?.let(::restore)
        }

        private fun restore(snapshot: FormSnapshot) {
            setFields(snapshot.values)
            savedState[KEY_EFFORT] = snapshot.effort
            savedState[KEY_SELECTED_SET] = snapshot.selectedSetId
        }

        /** The screen is switching to the member [SupersetJumpUi.exerciseId]: clears the jump so it happens once. */
        fun onJumpDone() {
            savedState[KEY_JUMP] = null
        }

        /** Raises the notice when the stored set is a new record and the user tracks records. */
        private suspend fun noteNewRecord(result: SaveSetResult) {
            if (isNotedRecord(result)) {
                savedState[KEY_RECORD_NOTICE_FOR] = null
                savedState[KEY_RECORD_NOTICE] = true
            }
        }

        private suspend fun isNotedRecord(result: SaveSetResult): Boolean =
            result is SaveSetResult.Saved && result.isNewRecord && settings.trackPersonalRecords.first()

        /** The "New personal record" notice is on screen: clears it so it is not shown again (not after rotation). */
        fun onRecordNoticeShown() {
            savedState[KEY_RECORD_NOTICE] = false
        }

        /**
         * Writes the field values to the selected set and deselects it. While "Track effort" is on the effort row's
         * choice is written too (a cleared row clears the set's effort); while it is off the stored effort stays.
         */
        fun onUpdateClick() {
            val id = selectedSetId.value ?: return
            val values = currentValues
            val chosen = Effort.ofStored(effortValue.value)
            viewModelScope.launch {
                val exercise = exercises.getExercise(exerciseId) ?: return@launch
                val effort = if (settings.trackEffort.first()) EffortEdit.To(chosen) else EffortEdit.Keep
                noteNewRecord(updateSet(exercise, id, values, effort))
                savedState[KEY_SELECTED_SET] = null
                clearEffort()
                backToPlan()
            }
        }

        private fun clearEffort() {
            savedState[KEY_EFFORT] = null
        }

        /** The notes action was tapped: shows the exercise's notes and link. */
        fun onNotesOpen() = notesPanel.open()

        /** The notes panel was closed; an unsaved edit is dropped. */
        fun onNotesClose() = notesPanel.close()

        /** "Edit" in the notes panel: the stored notes and link become editable in place. */
        fun onNotesEdit() = notesPanel.edit()

        fun onNotesDraftChange(notes: String) = notesPanel.onNotesChange(notes)

        fun onLinkDraftChange(link: String) = notesPanel.onLinkChange(link)

        /** Stores the edited notes and link (a refused link stores nothing) and shows them again. */
        fun onNotesSave() = notesPanel.save()

        /**
         * Empties the fields and the effort row; the distance unit stays as chosen. In the drop state it leaves it
         * instead and puts the form back as it was before Drop, as "Not a drop" does.
         */
        fun onClearClick() {
            if (drops.plannedDropId != null) return onNotADropClick()
            val before = drops.leave()
            if (before != null) return restore(before)
            setFields(SetValues.Empty.copy(distanceUnit = currentUnit))
            clearEffort()
        }

        /**
         * Selects the set and loads its values and effort into the fields, or deselects it if it already is selected
         * (the fields keep their values, the effort row is cleared: its choice was that set's).
         */
        fun onSetClick(setId: Long) {
            if (selectedSetId.value == setId) {
                savedState[KEY_SELECTED_SET] = null
                clearEffort()
                viewModelScope.launch { backToPlan() }
                return
            }
            viewModelScope.launch {
                val set = workouts.getSet(setId) ?: return@launch
                select(set)
            }
        }

        /** Selects the set of this day and loads its values into the fields (used from the history); never deselects. */
        fun onEditSet(setId: Long) {
            viewModelScope.launch {
                val set =
                    workouts.getSet(setId)?.takeIf { it.exerciseId == exerciseId && it.date == date } ?: return@launch
                select(set)
            }
        }

        private fun select(set: WorkoutSet) {
            // Selecting a set leaves the drop state: the form is now that set's.
            leaveDropState()
            setFields(SetValues.of(set))
            savedState[KEY_EFFORT] = set.effort?.value
            savedState[KEY_SELECTED_SET] = set.id
        }

        /**
         * The checkbox of set [setId] was ticked or unticked. Only the completed flag is written. A tick may also
         * select the next incomplete set ("Auto-select next set") and, when it completes the exercise, open the
         * question whether to go on to the next exercise that still has incomplete sets, and a tick that completes
         * today's workout may stop the workout timer (auto-stop, LOG-10, in [CompleteSetUseCase]). Unticking does
         * none of these. Does nothing while "Mark sets complete" is off.
         */
        fun onSetCompletedChange(
            setId: Long,
            isCompleted: Boolean,
        ) {
            viewModelScope.launch {
                if (!settings.markSetsComplete.first()) return@launch
                val held = completeSet(setId, isCompleted, holdForPlannedDrops = true)
                if (!isCompleted) return@launch
                // A ticked planned set with planned drops: the form takes them first (EFF-04).
                val takesDrops = held && takePlannedDropsAfterTick(setId)
                if (held && !takesDrops) finishPlannedDrops(setId, RestTrigger.SET_TICKED)
                val sets = workouts.observeSetsOn(date, exerciseId).first()
                if (!takesDrops && settings.autoSelectNextSet.first()) {
                    // A planned set is not selected by hand: the form stands on the next planned set by itself.
                    SetCompletion.nextSetToSelect(sets, setId)?.let { next ->
                        if (next.isPlanned) deselectToPlan(sets) else select(next)
                    }
                }
                if (SetCompletion.finishesExercise(sets, setId)) {
                    val day = SetCompletion.dayProgress(workouts.observeSetsOn(date).first())
                    savedState[KEY_OFFERED_EXERCISE] = SetCompletion.nextExerciseWithIncompleteSets(day, exerciseId)
                }
            }
        }

        private suspend fun takePlannedDropsAfterTick(setId: Long): Boolean {
            planned.saving(setId)
            return enterPlannedDrop(setId, HeldFollowUps(setId, RestTrigger.SET_TICKED, false))
        }

        private fun deselectToPlan(sets: List<WorkoutSet>) {
            savedState[KEY_SELECTED_SET] = null
            clearEffort()
            followPlan(sets, reload = true)
        }

        /** The question about the next exercise was answered, either way; it is not asked again for this tick. */
        fun onNextExerciseAnswered() {
            savedState[KEY_OFFERED_EXERCISE] = null
        }

        /** Asks to confirm deleting the selected set. */
        fun onDeleteClick() {
            if (selectedSetId.value != null) savedState[KEY_CONFIRMING_DELETE] = true
        }

        fun onDeleteDismiss() {
            savedState[KEY_CONFIRMING_DELETE] = false
        }

        /** Deletes the selected set; the fields keep their values, the effort row is cleared. */
        fun onDeleteConfirm() {
            savedState[KEY_CONFIRMING_DELETE] = false
            val id = selectedSetId.value ?: return
            savedState[KEY_SELECTED_SET] = null
            clearEffort()
            viewModelScope.launch {
                deleteSet(id)
                backToPlan()
            }
        }

        /** Opens the comment dialog of the set, filled with its comment. The set is not selected. */
        fun onCommentClick(setId: Long) {
            viewModelScope.launch {
                val set = workouts.getSet(setId) ?: return@launch
                savedState[KEY_COMMENT_DRAFT] = set.comment
                savedState[KEY_COMMENT_SET] = setId
            }
        }

        /** The text in the comment field changed to [text]. */
        fun onCommentChange(text: String) {
            savedState[KEY_COMMENT_DRAFT] = CommentText.limit(text)
        }

        /** Stores [text] as the comment of the set of the open dialog; a blank text removes the comment. */
        fun onCommentSave(text: String) {
            val id = commentSetId.value ?: return
            closeCommentDialog()
            viewModelScope.launch { workouts.updateSetComment(id, CommentText.normalize(text)) }
        }

        /** Removes the comment of the set of the open dialog. */
        fun onCommentDelete() {
            val id = commentSetId.value ?: return
            closeCommentDialog()
            viewModelScope.launch { workouts.updateSetComment(id, null) }
        }

        fun onCommentDismiss() = closeCommentDialog()

        /** The sets were dropped in the order [setIds]: stores it, renumbered 1, 2, 3, ... */
        fun onSetsReorder(setIds: List<Long>) = changeOrder { reorderSets(date, exerciseId, setIds) }

        /**
         * Moves the set [setId] one place up ([by] -1) or down (1), as TalkBack's "Move up" and "Move down" do: past a
         * whole set with its drops, and with its own drops along.
         */
        fun onSetMove(
            setId: Long,
            by: Int,
        ) = changeOrder {
            val sets = DropChains.ordered(workouts.observeSetsOn(date, exerciseId).first())
            val ids = DropChains.heads(sets).map { it.id }
            moved(ids, setId, by)?.let { reorderSets(date, exerciseId, it) }
        }

        /** The day's exercises were dropped in the order [exerciseIds] (in the "Exercises" panel): stores it. */
        fun onExercisesReorder(exerciseIds: List<Long>) = changeOrder { workouts.reorderExercises(date, exerciseIds) }

        /**
         * Moves the exercise [id] one place up ([by] -1) or down (1) in the day's order: a member of a superset within
         * it, another exercise past a whole superset ([SupersetOrder.moveExercise]).
         */
        fun onExerciseMove(
            id: Long,
            by: Int,
        ) = changeOrder {
            val ids = WorkoutOrder.exerciseIds(workouts.observeSetsOn(date).first())
            val groups = supersets.observeSupersetsOn(date).first().map { it.exerciseIds }
            SupersetOrder.moveExercise(ids, groups, id, by)?.let { workouts.reorderExercises(date, it) }
        }

        /** Moves the whole superset of [memberId] one block up ([by] -1) or down (1) ([SupersetOrder.moveGroup]). */
        fun onSupersetMove(
            memberId: Long,
            by: Int,
        ) = changeOrder {
            val ids = WorkoutOrder.exerciseIds(workouts.observeSetsOn(date).first())
            val groups = supersets.observeSupersetsOn(date).first().map { it.exerciseIds }
            SupersetOrder.moveGroup(ids, groups, memberId, by)?.let { workouts.reorderExercises(date, it) }
        }

        private fun changeOrder(write: suspend () -> Unit) {
            viewModelScope.launch { orderWrites.withLock { write() } }
        }

        private fun closeCommentDialog() {
            savedState[KEY_COMMENT_SET] = null
            savedState[KEY_COMMENT_DRAFT] = ""
        }

        private companion object {
            const val KEY_WEIGHT_KG = "weightKg"
            const val KEY_REPS = "reps"
            const val KEY_DISTANCE_METRES = "distanceMetres"
            const val KEY_DISTANCE_UNIT = "distanceUnit"
            const val KEY_DURATION_SECONDS = "durationSeconds"
            const val KEY_SELECTED_SET = "selectedSet"
            const val KEY_EFFORT = "effort"
            const val KEY_CONFIRMING_DELETE = "confirmingDelete"
            const val KEY_COMMENT_SET = "commentSet"
            const val KEY_COMMENT_DRAFT = "commentDraft"
            const val KEY_OFFERED_EXERCISE = "offeredExercise"
            const val KEY_RECORD_NOTICE = "recordNotice"
            const val KEY_RECORD_NOTICE_FOR = "recordNoticeFor"
            const val KEY_CARRIED_NOTICE_TAKEN = "carriedNoticeTaken"
            const val KEY_JUMP = "supersetJump"
        }
    }

private data class Entry(
    val weightKg: Double?,
    val reps: Int?,
    val distanceMetres: Double,
    val distanceUnitName: String,
    val durationSeconds: Long,
)

private data class Selection(
    val selectedSetId: Long?,
    val isConfirmingDelete: Boolean,
    val commentSetId: Long?,
    val commentDraft: String,
    val standingId: Long?,
)

/** The inputs of the form: the fields, the selection, the effort row and the drop state with the drop steps. */
private data class FormInputs(
    val entry: Entry,
    val selection: Selection,
    val effortRow: Pair<Boolean, Int?>,
    val drop: Pair<DropSaved, DropSteps>,
)

private data class Completion(
    val isEnabled: Boolean,
    val daySets: List<WorkoutSet>,
    val offeredExerciseId: Long?,
    val supersets: List<Superset>,
)

/**
 * The display settings, the notes panel, the superset jump with its record notice, the rest timer, and what the
 * weight suggestion needs (EFF-05).
 */
private data class Panels(
    val display: Pair<Boolean, Boolean>,
    val notesPanel: NotesPanelUi?,
    val jump: Pair<LongArray?, Long?>,
    val restTimer: RestTimerUi,
    val suggestion: SuggestionInputs,
)

/** What ticking sets off adds to the screen: the setting, the exercise list and the open question, if any. */
private data class CompletionState(
    val isEnabled: Boolean,
    val dayExercises: List<DayExerciseUi>,
    val question: NextExerciseQuestionUi?,
)

/** [ids] with [id] moved [by] places, or null when it is not there or cannot move that far. */
private fun moved(
    ids: List<Long>,
    id: Long,
    by: Int,
): List<Long>? {
    val from = ids.indexOf(id)
    val to = from + by
    return if (from < 0 || to !in ids.indices) null else ListOrdering.move(ids, from, to)
}

/** The exercise list and the question from the day's sets, read fresh each time so deleted sets and exercises drop out. */
private fun completionState(
    exercise: Exercise?,
    completion: Completion,
    allExercises: List<Exercise>,
): CompletionState {
    val day = SetCompletion.dayProgress(completion.daySets)
    val names = allExercises.associate { it.id to it.name }
    val supersetOf =
        completion.supersets
            .flatMap { superset ->
                superset.exerciseIds.map { it to SupersetLabel.of(superset) }
            }.toMap()
    // The exercise being opened is listed even before its first set, at the end where its first set would land.
    val entries =
        if (exercise == null || day.any { it.exerciseId == exercise.id }) {
            day
        } else {
            day + ExerciseProgress(exercise.id, CompletionProgress(0, 0))
        }
    val dayExercises =
        entries.mapNotNull { entry ->
            names[entry.exerciseId]?.let { name ->
                DayExerciseUi(
                    entry.exerciseId,
                    name,
                    entry.progress,
                    isCurrent = entry.exerciseId == exercise?.id,
                    // Before its first set the open exercise is not part of the day's order yet.
                    canMove = entry.progress.total > 0,
                    superset = supersetOf[entry.exerciseId],
                )
            }
        }
    val offered = day.firstOrNull { it.exerciseId == completion.offeredExerciseId && it.progress.remaining > 0 }
    val question = offered?.let { o -> names[o.exerciseId]?.let { NextExerciseQuestionUi(o.exerciseId, it) } }
    return CompletionState(completion.isEnabled, dayExercises, question)
}

/** Builds what the screen shows from the stored data and the field values; the rules come from domain. */
private fun stateFor(
    exercise: Exercise?,
    date: LocalDate,
    sets: List<WorkoutSet>,
    scale: WeightScale,
    form: FormInputs,
): TrainingUiState {
    val entry = form.entry
    val selection = form.selection
    val units = scale.units
    // A set and its drops are numbered as one set, the drops directly under it (EFF-03).
    val numbered = DropChains.numbered(sets)
    val selected = selection.selectedSetId?.takeIf { id -> sets.any { it.id == id } }
    val unit = DistanceUnit.valueOf(entry.distanceUnitName)
    val values =
        SetValues(
            weightKg = entry.weightKg ?: 0.0,
            reps = entry.reps ?: 0,
            distanceMetres = entry.distanceMetres,
            distanceUnit = unit,
            durationSeconds = entry.durationSeconds,
        )
    val error =
        exercise?.let {
            val stored = values.forType(it.type)
            SetValidation.validate(
                it.type,
                WorkoutSet(
                    exerciseId = it.id,
                    date = date,
                    weightKg = stored.weightKg,
                    reps = stored.reps,
                    distanceMetres = stored.distanceMetres,
                    durationSeconds = stored.durationSeconds,
                ),
            )
        }
    return TrainingUiState(
        isLoading = entry.weightKg == null || exercise == null,
        exerciseName = exercise?.name.orEmpty(),
        exerciseType = exercise?.type,
        unitSystem = units,
        weightIncrement = scale.increment,
        weight = UnitConverter.toDisplayWeight(values.weightKg, units),
        reps = values.reps,
        distance = DistanceConversion.toDisplay(values.distanceMetres, unit),
        distanceUnit = unit,
        durationSeconds = values.durationSeconds,
        sets = numbered,
        selectedSetId = selected,
        standingSetId = selection.standingId?.takeIf { id -> sets.any { it.id == id && it.isPlanned } },
        canSave = exercise != null && error == null,
        saveError = error,
        isConfirmingDelete = selection.isConfirmingDelete && selected != null,
        deletion = deletionOf(selected, numbered),
        drop =
            dropUiFor(exercise?.type, numbered, selected, form.drop.first, form.drop.second, scale, entry.weightKg),
        commentDialog =
            sets.firstOrNull { it.id == selection.commentSetId }?.let { set ->
                SetCommentDialogUi(setId = set.id, text = selection.commentDraft, canDelete = set.comment.isNotEmpty())
            },
    )
}

private fun TrainingUiState.withCompletion(completion: CompletionState) =
    copy(
        markSetsComplete = completion.isEnabled,
        dayExercises = completion.dayExercises,
        nextExerciseQuestion = completion.question,
    )

/** What deleting the [selected] set of [numbered] takes along, for the confirmation (EFF-03). */
private fun deletionOf(
    selected: Long?,
    numbered: List<NumberedSet>,
): SetDeletionUi {
    val set = numbered.firstOrNull { it.set.id == selected } ?: return SetDeletionUi()
    return SetDeletionUi(
        isDrop = set.isDrop,
        drops = numbered.count { it.isDrop && it.set.parentSetId == selected },
    )
}
