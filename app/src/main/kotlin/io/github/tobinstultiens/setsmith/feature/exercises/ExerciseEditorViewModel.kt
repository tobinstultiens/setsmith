package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseIncrement
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseLink
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseMeasures
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseRules
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.IncrementError
import io.github.tobinstultiens.setsmith.core.domain.calc.LinkError
import io.github.tobinstultiens.setsmith.core.domain.calc.RestTime
import io.github.tobinstultiens.setsmith.core.domain.calc.RestTimeError
import io.github.tobinstultiens.setsmith.core.domain.calc.SetField
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeImpact
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitChangeMode
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseContents
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.ExerciseDraft
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveCategoryResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveCategoryUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveExerciseResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveExerciseUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.WeightUnitDecision
import io.github.tobinstultiens.setsmith.navigation.ExerciseEditorKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A category the exercise can be put in. */
data class EditorCategoryUi(
    val id: Long,
    val name: String,
    val color: Int,
)

/**
 * The exercise being created or changed.
 *
 * [nameError] is the error to show under the name field: a taken name as soon as it is typed, an empty name once
 * the field has been edited. [appUnitSystem] names the unit "app default" stands for. [showsWeightUnit] is true for
 * types that record weight; the unit and the increment are only offered for them. [formGeneration] changes when
 * "Save and new" empties the form, so the text fields start over. [lastSaved] names the exercise "Save and new" stored
 * last. [typeChange], [unitChange] and [deletion] are set while their confirmation is open. [isFinished] turns true
 * once the exercise is saved or deleted; the screen then closes.
 *
 * The permanent extras (EXR-03): [link] with [linkError] as typed; [weightIncrement], the number in the increment
 * field in [incrementUnit] (the unit the form's weight unit resolves to), null when empty, with [appIncrement] (the
 * app's increment in that unit) as what an empty field means; [restSeconds] (0 means the app's default);
 * [defaultGraph] out of [graphOptions] (the metrics of the form's type, none for a type without any); [isFavourite].
 *
 * The rework (UI-14): [measures] are the one or two measures the type records, in the order they were chosen (the
 * earliest first; a loaded type's own order), what the "What you log" toggles show. [loggedSets] and [storedType] are
 * what an existing exercise holds now, for the line under the toggles. [moreOptionsOpen] is the state of the new
 * page's "More options": the user's choice, and open whenever a field inside it has an error. [appRestSeconds] is
 * what "App default" means for the rest time. [equipment] is the kinds of equipment chosen (EQP-02), none for none.
 */
data class ExerciseEditorUiState(
    val isLoading: Boolean = true,
    val isNew: Boolean = true,
    val storedName: String = "",
    val name: String = "",
    val notes: String = "",
    val categoryId: Long = 0,
    val categories: List<EditorCategoryUi> = emptyList(),
    val type: ExerciseType = ExerciseType.WEIGHT_AND_REPS,
    val weightUnit: ExerciseWeightUnit = ExerciseWeightUnit.APP_DEFAULT,
    val appUnitSystem: UnitSystem = UnitSystem.Default,
    val nameError: ExerciseNameError? = null,
    val canSave: Boolean = false,
    val formGeneration: Int = 0,
    val lastSaved: String? = null,
    val typeChange: PendingTypeChange? = null,
    val unitChange: PendingUnitChange? = null,
    val deletion: PendingExerciseDeletion? = null,
    val isFinished: Boolean = false,
    val link: String = "",
    val linkError: LinkError? = null,
    val weightIncrement: Double? = null,
    val incrementUnit: UnitSystem = UnitSystem.Default,
    val appIncrement: Double = 0.0,
    val incrementError: IncrementError? = null,
    val restSeconds: Long = 0,
    val restError: RestTimeError? = null,
    val defaultGraph: GraphMetric? = null,
    val graphOptions: List<GraphMetric> = emptyList(),
    val isFavourite: Boolean = false,
    val newCategory: NewCategoryUi? = null,
    val measures: List<SetField> = ExerciseMeasures.measuresOf(ExerciseType.WEIGHT_AND_REPS),
    val equipment: Set<Equipment> = emptySet(),
    val moreOptionsOpen: Boolean = false,
    val loggedSets: Int = 0,
    val storedType: ExerciseType = ExerciseType.WEIGHT_AND_REPS,
    val appRestSeconds: Long = 0,
) {
    val showsWeightUnit: Boolean get() = type.hasWeight
}

/**
 * The open type-change confirmation: what the change does, as counted when it opened. [countsChanged] is true when
 * the user had confirmed other numbers and has to confirm these instead.
 */
data class PendingTypeChange(
    val impact: TypeChangeImpact,
    val countsChanged: Boolean,
)

/**
 * The open weight-unit question: the weights are shown in [from] now and will be shown in [to].
 * [convertedExample] is what [WeightUnitRules.EXAMPLE_WEIGHT] in [from] is shown as after converting.
 */
data class PendingUnitChange(
    val from: UnitSystem,
    val to: UnitSystem,
) {
    val example: Double get() = WeightUnitRules.EXAMPLE_WEIGHT
    val convertedExample: Double get() = WeightUnitRules.convertedExample(from, to)
}

/** The open delete confirmation, with the logged sets, routines and goals counted when it opened. */
data class PendingExerciseDeletion(
    val contents: ExerciseContents,
    val countsChanged: Boolean,
)

/**
 * Creates an exercise or changes, moves and deletes one. The draft (every field, whether the name was edited) and
 * an open confirmation with the numbers it shows are kept in the [SavedStateHandle], so they survive rotation and
 * the app being killed. The rules are in domain: the name is checked with [ExerciseRules] as it is typed, and
 * [SaveExerciseUseCase] decides which questions a change needs and checks everything again when it writes.
 */
@HiltViewModel(assistedFactory = ExerciseEditorViewModel.Factory::class)
class ExerciseEditorViewModel
    @AssistedInject
    constructor(
        @Assisted private val key: ExerciseEditorKey,
        private val exercises: ExerciseRepository,
        private val orderedCategories: ObserveCategoriesInOrderUseCase,
        private val settings: SettingsRepository,
        private val saveExercise: SaveExerciseUseCase,
        private val saveCategory: SaveCategoryUseCase,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private val isNew = key.exerciseId == ExerciseEditorKey.NEW_EXERCISE
        private var writing: Job? = null

        private data class Fields(
            val name: String?,
            val notes: String,
            val categoryId: Long,
            val type: String,
            val weightUnit: String,
        )

        private data class Flags(
            val nameEdited: Boolean,
            val generation: Int,
            val lastSaved: String?,
            val isFinished: Boolean,
        )

        private data class Dialogs(
            val typeChange: PendingTypeChange?,
            val unitChange: PendingUnitChange?,
            val deletion: PendingExerciseDeletion?,
        )

        /** The extras as they are in the draft; the increment as typed ([incrementEdited]) or as stored. */
        private data class Extras(
            val link: String,
            val increment: Double?,
            val incrementEdited: Boolean,
            val restSeconds: Long,
            val graphCode: String?,
            val isFavourite: Boolean,
            val storedIncrementKg: Double?,
        )

        /** What an existing exercise holds, as counted when the form opened, and the form's own view state. */
        private data class View(
            val measureOrder: String?,
            val moreOptionsOpen: Boolean,
            val loggedSets: Int,
            val storedType: String?,
            val equipment: String,
        )

        /** What "app default" means in the form: the unit its weights resolve to, the weight step and the rest time. */
        private data class AppDefaults(
            val unit: UnitSystem,
            val increment: Double,
            val restSeconds: Long,
        )

        private val newCategory = NewCategoryDraft(savedState)

        private val viewFlow: Flow<View> =
            combine(
                savedState.getStateFlow<String?>(KEY_MEASURES, null),
                savedState.getStateFlow(KEY_MORE_OPEN, false),
                savedState.getStateFlow(KEY_LOGGED_SETS, 0),
                savedState.getStateFlow<String?>(KEY_STORED_TYPE, null),
                savedState.getStateFlow(KEY_EQUIPMENT, ""),
                ::View,
            )

        private val fields: Flow<Fields> =
            combine(
                savedState.getStateFlow<String?>(KEY_NAME, null),
                savedState.getStateFlow(KEY_NOTES, ""),
                savedState.getStateFlow(KEY_CATEGORY, 0L),
                savedState.getStateFlow(KEY_TYPE, ExerciseType.WEIGHT_AND_REPS.name),
                savedState.getStateFlow(KEY_WEIGHT_UNIT, ExerciseWeightUnit.APP_DEFAULT.name),
                ::Fields,
            )

        private val flags: Flow<Flags> =
            combine(
                savedState.getStateFlow(KEY_NAME_EDITED, false),
                savedState.getStateFlow(KEY_GENERATION, 0),
                savedState.getStateFlow<String?>(KEY_LAST_SAVED, null),
                savedState.getStateFlow(KEY_FINISHED, false),
                ::Flags,
            )

        private val dialogs: Flow<Dialogs> =
            combine(
                combine(
                    savedState.getStateFlow<IntArray?>(KEY_TYPE_CHANGE, null),
                    savedState.getStateFlow<String?>(KEY_TYPE_CHANGE_TYPES, null),
                    savedState.getStateFlow(KEY_TYPE_CHANGE_CHANGED, false),
                ) { counts, types, changed -> impactOf(counts, types)?.let { PendingTypeChange(it, changed) } },
                savedState.getStateFlow<String?>(KEY_UNIT_CHANGE, null),
                combine(
                    savedState.getStateFlow<Int?>(KEY_DELETION, null),
                    combine(
                        savedState.getStateFlow(KEY_DELETION_ROUTINES, 0),
                        savedState.getStateFlow(KEY_DELETION_GOALS, 0),
                        ::Pair,
                    ),
                    savedState.getStateFlow(KEY_DELETION_CHANGED, false),
                ) { count, (routines, goals), changed ->
                    count?.let { PendingExerciseDeletion(ExerciseContents(it, routines, goals), changed) }
                },
            ) { typeChange, unitChange, deletion -> Dialogs(typeChange, unitChangeOf(unitChange), deletion) }

        private val extras: Flow<Extras> =
            combine(
                combine(
                    savedState.getStateFlow(KEY_LINK, ""),
                    savedState.getStateFlow<Double?>(KEY_INCREMENT, null),
                    savedState.getStateFlow(KEY_INCREMENT_EDITED, false),
                    ::Triple,
                ),
                savedState.getStateFlow(KEY_REST, 0L),
                savedState.getStateFlow<String?>(KEY_GRAPH, null),
                savedState.getStateFlow(KEY_FAVOURITE, false),
                savedState.getStateFlow<Double?>(KEY_STORED_INCREMENT, null),
            ) { (link, increment, edited), rest, graph, favourite, storedIncrement ->
                Extras(link, increment, edited, rest, graph, favourite, storedIncrement)
            }

        // The unit the form's weight unit resolves to, with the app's increment in it (what an empty field means).
        @OptIn(ExperimentalCoroutinesApi::class)
        private val formUnit: Flow<AppDefaults> =
            combine(fields, settings.unitSystem, settings.lastRestSeconds) { fields, appSystem, rest ->
                WeightUnitRules.resolve(ExerciseWeightUnit.valueOf(fields.weightUnit), appSystem) to rest
            }.flatMapLatest { (unit, rest) -> settings.weightIncrement(unit).map { AppDefaults(unit, it, rest) } }

        val uiState: StateFlow<ExerciseEditorUiState> =
            combine(
                exercises.observeExercises(),
                orderedCategories(),
                settings.unitSystem,
                combine(fields, flags, dialogs, ::Triple),
                combine(
                    combine(extras, viewFlow, ::Pair),
                    formUnit,
                    newCategory.ui(orderedCategories().map { it.categories }),
                    ::Triple,
                ),
            ) { all, ordered, appSystem, (fields, flags, dialogs), (extrasAndView, unit, newCategoryUi) ->
                val (extras, view) = extrasAndView
                val name = fields.name
                if (name == null) {
                    ExerciseEditorUiState(isNew = isNew, isFinished = flags.isFinished)
                } else {
                    val categories = ordered.categories.map { EditorCategoryUi(it.id, it.name, it.color) }
                    val error = ExerciseRules.nameError(name, key.exerciseId, all)
                    val stored = all.firstOrNull { it.id == key.exerciseId }
                    val type = ExerciseType.valueOf(fields.type)
                    val draftValid = extrasDraft(extras).hasValidExtras
                    ExerciseEditorUiState(
                        isLoading = false,
                        isNew = isNew,
                        storedName = stored?.name.orEmpty(),
                        name = name,
                        notes = fields.notes,
                        categoryId = fields.categoryId,
                        categories = categories,
                        type = ExerciseType.valueOf(fields.type),
                        weightUnit = ExerciseWeightUnit.valueOf(fields.weightUnit),
                        appUnitSystem = appSystem,
                        nameError = error.takeIf { it == ExerciseNameError.TAKEN || flags.nameEdited },
                        canSave =
                            error == null &&
                                draftValid &&
                                categories.any { it.id == fields.categoryId } &&
                                (isNew || stored != null),
                        formGeneration = flags.generation,
                        lastSaved = flags.lastSaved,
                        typeChange = dialogs.typeChange,
                        unitChange = dialogs.unitChange,
                        deletion = dialogs.deletion,
                        isFinished = flags.isFinished,
                    ).withExtras(extras, type, unit).withView(view, type).copy(newCategory = newCategoryUi)
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExerciseEditorUiState(isNew = isNew))

        /** The extras of the form as the screen shows them; the rules come from domain. */
        private fun ExerciseEditorUiState.withExtras(
            extras: Extras,
            type: ExerciseType,
            unit: AppDefaults,
        ): ExerciseEditorUiState {
            val incrementUnit = unit.unit
            val appIncrement = unit.increment
            // An increment the user did not touch is the stored one, shown in the unit the form resolves to now.
            val increment =
                if (extras.incrementEdited) {
                    extras.increment
                } else {
                    extras.storedIncrementKg?.let { UnitConverter.toDisplayWeight(it, incrementUnit) }
                }
            return copy(
                link = extras.link,
                linkError = ExerciseLink.error(extras.link),
                weightIncrement = increment,
                incrementUnit = incrementUnit,
                appIncrement = appIncrement,
                incrementError = if (extras.incrementEdited) ExerciseIncrement.error(extras.increment) else null,
                restSeconds = extras.restSeconds,
                restError = RestTime.error(extras.restSeconds),
                defaultGraph = GraphMetric.keptFor(GraphMetric.fromCode(extras.graphCode), type),
                graphOptions = GraphMetric.forType(type),
                isFavourite = extras.isFavourite,
                appRestSeconds = unit.restSeconds,
            )
        }

        /** The toggles' order of choice, what an existing exercise holds, and "More options" (open on an error). */
        private fun ExerciseEditorUiState.withView(
            view: View,
            type: ExerciseType,
        ): ExerciseEditorUiState =
            copy(
                measures = ExerciseMeasures.orderFor(type, view.measureOrder?.let(::measuresOf)),
                moreOptionsOpen = view.moreOptionsOpen || linkError != null || restError != null,
                loggedSets = view.loggedSets,
                storedType = view.storedType?.let(ExerciseType::valueOf) ?: type,
                equipment = equipmentOf(view.equipment),
            )

        init {
            // Not `contains`: getStateFlow above registers the key with its null default.
            if (savedState.get<String>(KEY_NAME) == null) viewModelScope.launch { startDraft() }
        }

        private suspend fun startDraft() {
            if (isNew) {
                val categories = orderedCategories().first().categories
                val preset = categories.firstOrNull { it.id == key.categoryId } ?: categories.firstOrNull()
                savedState[KEY_CATEGORY] = preset?.id ?: 0L
                savedState[KEY_NAME] = ""
                return
            }
            val stored = exercises.getExercise(key.exerciseId)
            if (stored == null) {
                // Deleted meanwhile (a stale back stack): there is nothing to edit.
                savedState[KEY_FINISHED] = true
                return
            }
            savedState[KEY_NOTES] = stored.notes
            savedState[KEY_CATEGORY] = stored.categoryId
            savedState[KEY_TYPE] = stored.type.name
            savedState[KEY_WEIGHT_UNIT] = stored.weightUnit.name
            savedState[KEY_LINK] = stored.link
            savedState[KEY_STORED_INCREMENT] = stored.weightIncrementKg
            savedState[KEY_REST] = stored.restSeconds ?: 0L
            savedState[KEY_GRAPH] = stored.defaultGraph?.code
            savedState[KEY_FAVOURITE] = stored.isFavourite
            savedState[KEY_EQUIPMENT] = equipmentCode(stored.equipment)
            savedState[KEY_STORED_TYPE] = stored.type.name
            savedState[KEY_LOGGED_SETS] = exercises.getExerciseContents(key.exerciseId)?.setCount ?: 0
            // Written last: its presence marks the draft as started.
            savedState[KEY_NAME] = stored.name
        }

        fun onNameChange(name: String) {
            if (savedState.get<String>(KEY_NAME) == null || name == savedState.get<String>(KEY_NAME)) return
            savedState[KEY_NAME] = name
            savedState[KEY_NAME_EDITED] = true
        }

        fun onNotesChange(notes: String) {
            if (savedState.get<String>(KEY_NAME) == null) return
            savedState[KEY_NOTES] = notes
        }

        fun onCategoryChange(categoryId: Long) {
            savedState[KEY_CATEGORY] = categoryId
        }

        /** Opens the "New category" dialog; nothing is stored until Create. */
        fun onNewCategory() {
            if (savedState.get<String>(KEY_NAME) == null || newCategory.isOpen) return
            viewModelScope.launch { newCategory.open(orderedCategories().first().categories.map { it.color }) }
        }

        fun onNewCategoryNameChange(name: String) = newCategory.setName(name)

        fun onNewCategoryColorChange(color: Int) = newCategory.setColor(color)

        /** Closes the dialog; nothing is created and the chosen category stays. */
        fun onNewCategoryDismiss() = newCategory.close()

        /**
         * Stores the category now, not with the exercise, and selects it. A name that is not accepted is shown as the
         * field's error and the dialog stays open.
         */
        fun onNewCategoryCreate() {
            val color = newCategory.color ?: return
            write {
                when (val result = saveCategory(SaveCategoryUseCase.NEW_CATEGORY, newCategory.name, color)) {
                    is SaveCategoryResult.Saved -> {
                        savedState[KEY_CATEGORY] = result.id
                        newCategory.close()
                    }

                    is SaveCategoryResult.InvalidName -> {
                        newCategory.markEdited()
                    }

                    SaveCategoryResult.InvalidColor, SaveCategoryResult.NotFound -> {
                        Unit
                    }
                }
            }
        }

        /** Chooses the type directly; the order of choice of the toggles starts over with the type's own order. */
        fun onTypeChange(type: ExerciseType) {
            savedState[KEY_TYPE] = type.name
            savedState[KEY_MEASURES] = null
        }

        /** Adds [kind] to the equipment of the draft, or takes it out when it is in. */
        fun onEquipmentToggle(kind: Equipment) {
            if (savedState.get<String>(KEY_NAME) == null) return
            val chosen = equipmentOf(savedState.get<String>(KEY_EQUIPMENT).orEmpty())
            savedState[KEY_EQUIPMENT] = equipmentCode(if (kind in chosen) chosen - kind else chosen + kind)
        }

        /** Taps one of the "What you log" toggles; the rule and the resulting type are domain's. */
        fun onMeasureToggle(measure: SetField) {
            val type = ExerciseType.valueOf(savedState.get<String>(KEY_TYPE) ?: ExerciseType.WEIGHT_AND_REPS.name)
            val order = ExerciseMeasures.orderFor(type, savedState.get<String>(KEY_MEASURES)?.let(::measuresOf))
            val toggled = ExerciseMeasures.toggle(order, measure)
            savedState[KEY_MEASURES] = toggled.joinToString(SEPARATOR) { it.name }
            savedState[KEY_TYPE] = ExerciseMeasures.typeOf(toggled).name
        }

        /** Opens or closes the new page's "More options". */
        fun onMoreOptionsChange(open: Boolean) {
            savedState[KEY_MORE_OPEN] = open
        }

        fun onWeightUnitChange(unit: ExerciseWeightUnit) {
            savedState[KEY_WEIGHT_UNIT] = unit.name
        }

        fun onLinkChange(link: String) {
            if (savedState.get<String>(KEY_NAME) == null) return
            savedState[KEY_LINK] = link
        }

        /**
         * The user typed [increment] (null: emptied the field), in the unit the form's weight unit resolves to. From
         * now on it is read in that unit when saving, rather than following a unit change like the stored one does.
         */
        fun onIncrementChange(increment: Double?) {
            savedState[KEY_INCREMENT] = increment
            savedState[KEY_INCREMENT_EDITED] = true
        }

        fun onRestChange(seconds: Long) {
            savedState[KEY_REST] = seconds.coerceAtLeast(0)
        }

        /** Chooses the default graph; null for none. */
        fun onDefaultGraphChange(metric: GraphMetric?) {
            savedState[KEY_GRAPH] = metric?.code
        }

        fun onFavouriteChange(isFavourite: Boolean) {
            savedState[KEY_FAVOURITE] = isFavourite
        }

        /** Stores the exercise and closes; questions the change needs open first. */
        fun save() = saveWith(andNew = false)

        /** Stores a new exercise and empties the name and notes for the next one; category, type and unit stay. */
        fun saveAndNew() {
            if (isNew) saveWith(andNew = true)
        }

        /** The user confirmed the type change with the numbers shown; the save goes on with them. */
        fun confirmTypeChange() {
            val shown = currentTypeChange() ?: return
            savedState[KEY_CONFIRMED_TYPE_CHANGE] = savedState.get<IntArray>(KEY_TYPE_CHANGE)
            savedState[KEY_CONFIRMED_TYPE_CHANGE_TYPES] = savedState.get<String>(KEY_TYPE_CHANGE_TYPES)
            clearTypeChange()
            write { submit(andNew = false, confirmedTypeChange = shown.impact, unitDecision = null) }
        }

        /** Closes the type-change confirmation; nothing is changed. */
        fun dismissTypeChange() {
            clearTypeChange()
            clearConfirmedTypeChange()
        }

        /** The user chose how to treat the logged weights; the save goes on with that choice. */
        fun chooseWeightUnitMode(mode: WeightUnitChangeMode) {
            val question = unitChangeOf(savedState.get<String>(KEY_UNIT_CHANGE)) ?: return
            savedState[KEY_UNIT_CHANGE] = null
            val decision = WeightUnitDecision(question.from, question.to, mode)
            write { submit(andNew = false, confirmedTypeChange = confirmedTypeChange(), unitDecision = decision) }
        }

        /** Closes the weight-unit question; nothing is changed. */
        fun dismissWeightUnitChange() {
            savedState[KEY_UNIT_CHANGE] = null
            clearConfirmedTypeChange()
        }

        /** Counts what deleting the exercise removes and opens the confirmation with that number. */
        fun requestDelete() {
            if (isNew) return
            write {
                val contents = exercises.getExerciseContents(key.exerciseId)
                if (contents == null) {
                    savedState[KEY_FINISHED] = true
                } else {
                    showDeletion(contents, countsChanged = false)
                }
            }
        }

        /**
         * Deletes the exercise with exactly the sets, routines and goals the confirmation showed. If they changed meanwhile, nothing is
         * deleted and the confirmation shows the new number instead.
         */
        fun confirmDelete() {
            val shown = savedState.get<Int>(KEY_DELETION) ?: return
            val routines = savedState.get<Int>(KEY_DELETION_ROUTINES) ?: 0
            val goals = savedState.get<Int>(KEY_DELETION_GOALS) ?: 0
            write {
                val confirmed = ExerciseContents(shown, routines, goals)
                when (val result = exercises.deleteExercise(key.exerciseId, confirmed)) {
                    is ExerciseDeletion.Deleted, ExerciseDeletion.NotFound -> {
                        dismissDelete()
                        savedState[KEY_FINISHED] = true
                    }

                    is ExerciseDeletion.Changed -> {
                        showDeletion(result.current, countsChanged = true)
                    }
                }
            }
        }

        fun dismissDelete() {
            savedState[KEY_DELETION] = null
            savedState[KEY_DELETION_ROUTINES] = 0
            savedState[KEY_DELETION_GOALS] = 0
            savedState[KEY_DELETION_CHANGED] = false
        }

        private fun saveWith(andNew: Boolean) {
            clearConfirmedTypeChange()
            write { submit(andNew, confirmedTypeChange = null, unitDecision = null) }
        }

        private suspend fun submit(
            andNew: Boolean,
            confirmedTypeChange: TypeChangeImpact?,
            unitDecision: WeightUnitDecision?,
        ) {
            val draft = currentDraft() ?: return
            when (val result = saveExercise(key.exerciseId, draft, confirmedTypeChange, unitDecision)) {
                is SaveExerciseResult.Saved -> {
                    clearConfirmedTypeChange()
                    if (andNew) startNext(ExerciseRules.normalizedName(draft.name)) else savedState[KEY_FINISHED] = true
                }

                is SaveExerciseResult.InvalidName -> {
                    savedState[KEY_NAME_EDITED] = true
                }

                is SaveExerciseResult.ConfirmTypeChange -> {
                    clearConfirmedTypeChange()
                    showTypeChange(result.impact, result.countsChanged)
                }

                is SaveExerciseResult.ChooseWeightUnitMode -> {
                    savedState[KEY_UNIT_CHANGE] = "${result.from.name}$SEPARATOR${result.to.name}"
                }

                SaveExerciseResult.NotFound -> {
                    savedState[KEY_FINISHED] = true
                }

                // The category list updates and Save stays off until one is chosen; saving again starts over. Invalid
                // extras are shown at their fields, which keep Save off.
                SaveExerciseResult.CategoryNotFound,
                SaveExerciseResult.Changed,
                is SaveExerciseResult.InvalidExtras,
                -> {
                    clearConfirmedTypeChange()
                }
            }
        }

        /** "Save and new": the same category, type and unit, an empty name, notes and extras. */
        private fun startNext(savedName: String) {
            savedState[KEY_NAME] = ""
            savedState[KEY_NOTES] = ""
            savedState[KEY_LINK] = ""
            savedState[KEY_INCREMENT] = null
            savedState[KEY_INCREMENT_EDITED] = false
            savedState[KEY_REST] = 0L
            savedState[KEY_GRAPH] = null
            savedState[KEY_FAVOURITE] = false
            savedState[KEY_EQUIPMENT] = ""
            savedState[KEY_NAME_EDITED] = false
            savedState[KEY_LAST_SAVED] = savedName
            savedState[KEY_GENERATION] = (savedState.get<Int>(KEY_GENERATION) ?: 0) + 1
        }

        private fun currentDraft(): ExerciseDraft? {
            val name = savedState.get<String>(KEY_NAME) ?: return null
            val extras =
                extrasDraft(
                    Extras(
                        link = savedState.get<String>(KEY_LINK).orEmpty(),
                        increment = savedState.get<Double>(KEY_INCREMENT),
                        incrementEdited = savedState.get<Boolean>(KEY_INCREMENT_EDITED) == true,
                        restSeconds = savedState.get<Long>(KEY_REST) ?: 0L,
                        graphCode = savedState.get<String>(KEY_GRAPH),
                        isFavourite = savedState.get<Boolean>(KEY_FAVOURITE) == true,
                        storedIncrementKg = null,
                    ),
                )
            return extras.copy(
                equipment = equipmentOf(savedState.get<String>(KEY_EQUIPMENT).orEmpty()),
                name = name,
                notes = savedState.get<String>(KEY_NOTES).orEmpty(),
                categoryId = savedState.get<Long>(KEY_CATEGORY) ?: 0L,
                type = ExerciseType.valueOf(savedState.get<String>(KEY_TYPE) ?: ExerciseType.WEIGHT_AND_REPS.name),
                weightUnit =
                    ExerciseWeightUnit.valueOf(
                        savedState.get<String>(KEY_WEIGHT_UNIT) ?: ExerciseWeightUnit.APP_DEFAULT.name,
                    ),
            )
        }

        /** A draft holding only [extras]; the caller fills in the rest. */
        private fun extrasDraft(extras: Extras) =
            ExerciseDraft(
                name = "",
                notes = "",
                categoryId = 0,
                type = ExerciseType.WEIGHT_AND_REPS,
                weightUnit = ExerciseWeightUnit.APP_DEFAULT,
                link = extras.link,
                weightIncrement = extras.increment,
                weightIncrementEdited = extras.incrementEdited,
                restSeconds = extras.restSeconds,
                defaultGraph = GraphMetric.fromCode(extras.graphCode),
                isFavourite = extras.isFavourite,
            )

        private fun showTypeChange(
            impact: TypeChangeImpact,
            countsChanged: Boolean,
        ) {
            savedState[KEY_TYPE_CHANGE_CHANGED] = countsChanged
            savedState[KEY_TYPE_CHANGE_TYPES] = "${impact.from.name}$SEPARATOR${impact.to.name}"
            savedState[KEY_TYPE_CHANGE] =
                intArrayOf(impact.affectedSets, impact.deletedSets, impact.deletedComments, impact.deletedGoals)
        }

        private fun clearTypeChange() {
            savedState[KEY_TYPE_CHANGE] = null
            savedState[KEY_TYPE_CHANGE_TYPES] = null
            savedState[KEY_TYPE_CHANGE_CHANGED] = false
        }

        private fun currentTypeChange(): PendingTypeChange? =
            impactOf(savedState.get<IntArray>(KEY_TYPE_CHANGE), savedState.get<String>(KEY_TYPE_CHANGE_TYPES))
                ?.let { PendingTypeChange(it, savedState.get<Boolean>(KEY_TYPE_CHANGE_CHANGED) == true) }

        private fun confirmedTypeChange(): TypeChangeImpact? =
            impactOf(
                savedState.get<IntArray>(KEY_CONFIRMED_TYPE_CHANGE),
                savedState.get<String>(KEY_CONFIRMED_TYPE_CHANGE_TYPES),
            )

        private fun clearConfirmedTypeChange() {
            savedState[KEY_CONFIRMED_TYPE_CHANGE] = null
            savedState[KEY_CONFIRMED_TYPE_CHANGE_TYPES] = null
        }

        private fun showDeletion(
            contents: ExerciseContents,
            countsChanged: Boolean,
        ) {
            savedState[KEY_DELETION_CHANGED] = countsChanged
            savedState[KEY_DELETION_ROUTINES] = contents.routineCount
            savedState[KEY_DELETION_GOALS] = contents.goalCount
            savedState[KEY_DELETION] = contents.setCount
        }

        /** Runs one write at a time and none after finishing, so a double tap cannot save or delete twice. */
        private fun write(block: suspend () -> Unit) {
            if (writing?.isActive == true || savedState.get<Boolean>(KEY_FINISHED) == true) return
            writing = viewModelScope.launch { block() }
        }

        @AssistedFactory
        interface Factory {
            fun create(key: ExerciseEditorKey): ExerciseEditorViewModel
        }

        private companion object {
            const val KEY_NAME = "name"
            const val KEY_NOTES = "notes"
            const val KEY_CATEGORY = "category"
            const val KEY_TYPE = "type"
            const val KEY_WEIGHT_UNIT = "weightUnit"
            const val KEY_NAME_EDITED = "nameEdited"
            const val KEY_GENERATION = "generation"
            const val KEY_LAST_SAVED = "lastSaved"
            const val KEY_TYPE_CHANGE = "typeChange"
            const val KEY_TYPE_CHANGE_TYPES = "typeChangeTypes"
            const val KEY_TYPE_CHANGE_CHANGED = "typeChangeChanged"
            const val KEY_CONFIRMED_TYPE_CHANGE = "confirmedTypeChange"
            const val KEY_CONFIRMED_TYPE_CHANGE_TYPES = "confirmedTypeChangeTypes"
            const val KEY_UNIT_CHANGE = "unitChange"
            const val KEY_DELETION = "deletion"
            const val KEY_DELETION_CHANGED = "deletionChanged"
            const val KEY_DELETION_ROUTINES = "deletionRoutines"
            const val KEY_DELETION_GOALS = "deletionGoals"
            const val KEY_LINK = "link"
            const val KEY_INCREMENT = "increment"
            const val KEY_INCREMENT_EDITED = "incrementEdited"
            const val KEY_STORED_INCREMENT = "storedIncrementKg"
            const val KEY_REST = "restSeconds"
            const val KEY_GRAPH = "defaultGraph"
            const val KEY_FAVOURITE = "favourite"
            const val KEY_FINISHED = "finished"
            const val KEY_EQUIPMENT = "equipment"
            const val KEY_MEASURES = "measures"
            const val KEY_MORE_OPEN = "moreOptionsOpen"
            const val KEY_LOGGED_SETS = "loggedSets"
            const val KEY_STORED_TYPE = "storedType"
            const val SEPARATOR = "|"
        }
    }

/**
 * The impact stored as its counts and its two types (`FROM|TO`), or null when none is stored. The goal count (PRG-07)
 * is the fourth; state saved by a version without it has three, read as no goals.
 */
private fun impactOf(
    counts: IntArray?,
    types: String?,
): TypeChangeImpact? {
    if (counts == null || types == null) return null
    val (from, to) = types.split("|").map(ExerciseType::valueOf)
    return TypeChangeImpact(
        from,
        to,
        affectedSets = counts[0],
        deletedSets = counts[1],
        deletedComments = counts[2],
        deletedGoals = counts.getOrElse(GOAL_COUNT) { 0 },
    )
}

private const val GOAL_COUNT = 3

/** The toggles' order of choice stored as its measures (`WEIGHT|REPS`). */
private fun measuresOf(stored: String): List<SetField> = stored.split("|").map(SetField::valueOf)

/** The equipment stored as its names (`DUMBBELL|KETTLEBELL`), empty for none. */
private fun equipmentOf(stored: String): Set<Equipment> =
    if (stored.isEmpty()) emptySet() else stored.split("|").map(Equipment::valueOf).toSet()

private fun equipmentCode(equipment: Set<Equipment>): String =
    Equipment.entries.filter { it in equipment }.joinToString("|") { it.name }

/** The weight-unit question stored as its two units (`FROM|TO`), or null when none is open. */
private fun unitChangeOf(units: String?): PendingUnitChange? =
    units?.split("|")?.map(UnitSystem::valueOf)?.let { (from, to) -> PendingUnitChange(from, to) }
