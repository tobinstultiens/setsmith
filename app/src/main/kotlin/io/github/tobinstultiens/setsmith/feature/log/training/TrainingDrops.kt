package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.DropChains
import io.github.tobinstultiens.setsmith.core.domain.calc.DropWeight
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.DropSteps
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.RestTrigger
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * The Drop button of the Track tab, its pop-up and the drop state of the form (EFF-03). The button is there only for
 * an exercise that logs weight ([isAvailable]); it is enabled ([canDrop]) when there is a set to drop from.
 *
 * @property sheet the pop-up "Drop to" while it is open, or null.
 * @property active the drop state of the form, or null while the form is for a set.
 */
data class DropUi(
    val isAvailable: Boolean = false,
    val canDrop: Boolean = false,
    val sheet: DropSheetUi? = null,
    val active: DropStateUi? = null,
)

/**
 * The pop-up "Drop to": the set it drops from (number [setNumber], weighing [setWeightKg]) and one [steps] entry per
 * drop step of the settings, largest first. Weights are stored kilograms, shown in the exercise's unit.
 */
data class DropSheetUi(
    val setNumber: Int,
    val setWeightKg: Double,
    val steps: List<DropStepUi>,
)

/** One button of the pop-up: [percent] of the set's weight, which is [weightKg] by the drop weight rule. */
data class DropStepUi(
    val percent: Int,
    val weightKg: Double,
)

/**
 * The form while it is for a drop of set [setNumber] (weighing [setWeightKg]): [percent] is the step that
 * filled the weight, or null once the weight was changed (the drop is then saved with that weight, without a
 * percentage). [isPlanned] is set while the form stands on a planned drop of that set (EFF-04).
 */
data class DropStateUi(
    val setNumber: Int,
    val setWeightKg: Double,
    val percent: Int?,
    val isPlanned: Boolean = false,
)

/** The form as it was before Drop: its values, its effort choice and its selected set; restored by "Not a drop". */
internal data class FormSnapshot(
    val values: SetValues,
    val effort: Int?,
    val selectedSetId: Long?,
)

/** What is stored of the drop state: see [TrainingDrops]. */
internal data class DropSaved(
    val sheetParentId: Long?,
    val parentId: Long?,
    val percent: Int?,
    val ruleWeightKg: Double?,
    val plannedDropId: Long? = null,
)

/**
 * The save or tick whose follow-ups wait while the form takes its set's planned drops (EFF-04): the rest timer
 * ([trigger], for the set [setId], the last one saved of the chain) and the superset jump with its record notice
 * ([isRecord]).
 */
internal data class HeldFollowUps(
    val setId: Long,
    val trigger: RestTrigger,
    val isRecord: Boolean,
)

/**
 * The drop state of the training screen, kept in [savedState] so the pop-up, the drop state and the form as it was
 * before survive rotation and the app being restored. It also keeps the planned drop the form stands on after its set
 * was saved or ticked (EFF-04) and what waits for those drops (the rest timer and the superset jump). It holds no rule: the parent comes from
 * [DropChains.dropParentFor], the weights from the drop weight rule ([DropWeight]), the save from `AddDropUseCase`.
 */
internal class TrainingDrops(
    private val savedState: SavedStateHandle,
) {
    val state: Flow<DropSaved> =
        combine(
            savedState.getStateFlow<Long?>(KEY_SHEET_PARENT, null),
            savedState.getStateFlow<Long?>(KEY_PARENT, null),
            savedState.getStateFlow<Int?>(KEY_PERCENT, null),
            savedState.getStateFlow<Double?>(KEY_RULE_WEIGHT, null),
            savedState.getStateFlow<Long?>(KEY_PLANNED_DROP, null),
            ::DropSaved,
        )

    /** The planned drop the form stands on (EFF-04), or null. */
    val plannedDropId: Long? get() = savedState[KEY_PLANNED_DROP]

    /** What waits for the planned drops (EFF-04), or null when nothing is held. */
    val held: HeldFollowUps?
        get() {
            val setId = savedState.get<Long>(KEY_HELD_SET) ?: return null
            val trigger = savedState.get<String>(KEY_HELD_TRIGGER)?.let(RestTrigger::valueOf) ?: return null
            return HeldFollowUps(setId, trigger, savedState.get<Boolean>(KEY_HELD_RECORD) == true)
        }

    /**
     * The form stands on the planned drop [dropId] of [parentId] ([percent] of its weight, [weightKg] by the drop
     * weight rule), while [held] waits for the drops to be saved or left. Unlike [enter] the form before is not kept:
     * leaving goes on to the next planned set.
     */
    fun enterPlanned(
        parentId: Long,
        dropId: Long,
        percent: Int?,
        weightKg: Double,
        held: HeldFollowUps,
    ) {
        savedState[KEY_SHEET_PARENT] = null
        savedState[KEY_PARENT] = parentId
        savedState[KEY_PERCENT] = percent
        savedState[KEY_RULE_WEIGHT] = weightKg
        savedState[KEY_PLANNED_DROP] = dropId
        savedState[KEY_HELD_SET] = held.setId
        savedState[KEY_HELD_TRIGGER] = held.trigger.name
        savedState[KEY_HELD_RECORD] = held.isRecord
    }

    /** Leaves the planned drops' state (EFF-04) and returns what waited for them, or null when nothing did. */
    fun leavePlanned(): HeldFollowUps? {
        val waiting = held
        for (key in ALL_KEYS + PLANNED_KEYS) savedState[key] = null
        return waiting
    }

    /** The set the form is a drop of, or null while it is for a set. */
    val parentId: Long? get() = savedState[KEY_PARENT]

    /** The set the open pop-up drops from, or null while it is closed. */
    val sheetParentId: Long? get() = savedState[KEY_SHEET_PARENT]

    val percent: Int? get() = savedState[KEY_PERCENT]

    val ruleWeightKg: Double? get() = savedState[KEY_RULE_WEIGHT]

    fun openSheet(parentId: Long) {
        savedState[KEY_SHEET_PARENT] = parentId
    }

    fun closeSheet() {
        savedState[KEY_SHEET_PARENT] = null
    }

    /**
     * The form becomes a drop of [parentId] to [percent], whose weight is [ruleWeightKg]. [before] is kept the first
     * time only, so choosing another step from the drop state still goes back to the form before the first Drop.
     */
    fun enter(
        parentId: Long,
        percent: Int,
        ruleWeightKg: Double,
        before: FormSnapshot,
    ) {
        if (savedState.get<Long>(KEY_PARENT) == null) keep(before)
        savedState[KEY_SHEET_PARENT] = null
        savedState[KEY_PARENT] = parentId
        savedState[KEY_PERCENT] = percent
        savedState[KEY_RULE_WEIGHT] = ruleWeightKg
    }

    /**
     * Leaves the drop state; returns the form as it was before Drop, or null when the form was not in it (or stood on
     * a planned drop: see [leavePlanned]).
     */
    fun leave(): FormSnapshot? {
        val inState = savedState.get<Long>(KEY_PARENT) != null
        val planned = plannedDropId != null
        val snapshot = if (inState && !planned) before() else null
        when {
            !inState -> Unit
            planned -> leavePlanned()
            else -> for (key in ALL_KEYS) savedState[key] = null
        }
        return snapshot
    }

    /** The form as it was before Drop, as [keep] stored it. */
    private fun before(): FormSnapshot? =
        savedState.get<DoubleArray>(KEY_BEFORE_VALUES)?.let {
            FormSnapshot(
                values =
                    SetValues(
                        weightKg = it[0],
                        reps = it[1].toInt(),
                        distanceMetres = it[2],
                        distanceUnit = DistanceUnit.valueOf(savedState[KEY_BEFORE_UNIT] ?: DistanceUnit.METRES.name),
                        durationSeconds = it[3].toLong(),
                    ),
                effort = savedState[KEY_BEFORE_EFFORT],
                selectedSetId = savedState[KEY_BEFORE_SELECTED],
            )
        }

    private fun keep(before: FormSnapshot) {
        val values = before.values
        savedState[KEY_BEFORE_VALUES] =
            doubleArrayOf(
                values.weightKg,
                values.reps.toDouble(),
                values.distanceMetres,
                values.durationSeconds.toDouble(),
            )
        savedState[KEY_BEFORE_UNIT] = values.distanceUnit.name
        savedState[KEY_BEFORE_EFFORT] = before.effort
        savedState[KEY_BEFORE_SELECTED] = before.selectedSetId
    }

    private companion object {
        const val KEY_SHEET_PARENT = "dropSheetParent"
        const val KEY_PARENT = "dropParent"
        const val KEY_PERCENT = "dropPercent"
        const val KEY_RULE_WEIGHT = "dropRuleWeightKg"
        const val KEY_BEFORE_VALUES = "dropBeforeValues"
        const val KEY_BEFORE_UNIT = "dropBeforeUnit"
        const val KEY_BEFORE_EFFORT = "dropBeforeEffort"
        const val KEY_BEFORE_SELECTED = "dropBeforeSelected"
        const val KEY_PLANNED_DROP = "dropPlanned"
        const val KEY_HELD_SET = "dropHeldSet"
        const val KEY_HELD_TRIGGER = "dropHeldTrigger"
        const val KEY_HELD_RECORD = "dropHeldRecord"
        val PLANNED_KEYS = listOf(KEY_PLANNED_DROP, KEY_HELD_SET, KEY_HELD_TRIGGER, KEY_HELD_RECORD)
        val ALL_KEYS =
            listOf(
                KEY_SHEET_PARENT,
                KEY_PARENT,
                KEY_PERCENT,
                KEY_RULE_WEIGHT,
                KEY_BEFORE_VALUES,
                KEY_BEFORE_UNIT,
                KEY_BEFORE_EFFORT,
                KEY_BEFORE_SELECTED,
            )
    }
}

/** The units of the exercise's weights: the unit they are shown in and the step of the weight field in that unit. */
internal data class WeightScale(
    val units: UnitSystem,
    val increment: Double,
)

/**
 * What the Drop button, its pop-up and the drop state show, from the day's [numbered] sets, the [selected] set, the
 * stored drop state [saved], the drop [steps] of the settings and the exercise's [type] and weight [scale]. [weightKg]
 * is the weight field, to tell whether the step's weight was changed.
 */
internal fun dropUiFor(
    type: ExerciseType?,
    numbered: List<NumberedSet>,
    selected: Long?,
    saved: DropSaved,
    steps: DropSteps,
    scale: WeightScale,
    weightKg: Double?,
): DropUi {
    if (type?.hasWeight != true) return DropUi()
    val sets = numbered.map { it.set }
    val numberOf = numbered.associate { it.set.id to it.number }
    val activeParent = saved.parentId?.let { id -> sets.firstOrNull { it.id == id } }
    val parent = activeParent ?: DropChains.dropParentFor(sets.firstOrNull { it.id == selected }, sets)
    val sheetParent = saved.sheetParentId?.let { id -> sets.firstOrNull { it.id == id } }
    return DropUi(
        isAvailable = true,
        // Never from a drop: one whose set is missing (after a restored backup) counts as a set but takes no drop.
        canDrop = parent != null && !parent.isPlanned && !parent.isDrop,
        sheet =
            sheetParent?.let { set ->
                DropSheetUi(
                    setNumber = numberOf[set.id] ?: 0,
                    setWeightKg = set.weightKg,
                    steps =
                        steps.percents.map { percent ->
                            DropStepUi(
                                percent,
                                DropWeight.kilograms(set.weightKg, percent, scale.increment, scale.units),
                            )
                        },
                )
            },
        active =
            activeParent?.let { set ->
                DropStateUi(
                    setNumber = numberOf[set.id] ?: 0,
                    setWeightKg = set.weightKg,
                    percent = saved.percent?.takeIf { weightKg == saved.ruleWeightKg },
                    isPlanned = saved.plannedDropId != null,
                )
            },
    )
}
