package io.github.tobinstultiens.setsmith.feature.routines

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineSupersetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetSelection
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSuperset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineSupersetRepository
import io.github.tobinstultiens.setsmith.shared.SupersetCreateUi
import io.github.tobinstultiens.setsmith.shared.SupersetEditorUi
import io.github.tobinstultiens.setsmith.shared.SupersetLabel
import io.github.tobinstultiens.setsmith.shared.SupersetMemberUi
import kotlinx.coroutines.flow.first

/**
 * What the superset part needs of [RoutineViewModel]: the routine exercise ids of a day in order ([order]),
 * [launch] (a block run one at a time with the day's other changes), [closeSelection] (ends selection mode after the
 * selected exercises were grouped) and [refused] (the day changed meanwhile, so a change was not made).
 */
internal class RoutineDaySupersetHost(
    val order: suspend (dayId: Long) -> List<Long>,
    val launch: (suspend () -> Unit) -> Unit,
    val closeSelection: () -> Unit,
    val refused: () -> Unit,
)

/**
 * The supersets of the days of a routine (RTN-03), with the same dialogs as on the home screen: creating one from the
 * selection and the editor of one. Every open dialog with what was typed in it is kept in the [SavedStateHandle], so
 * it survives rotation and the process being killed.
 */
internal class RoutineDaySupersets(
    savedState: SavedStateHandle,
    repository: RoutineSupersetRepository,
    host: RoutineDaySupersetHost,
) {
    private val keys = RoutineSupersetKeys(savedState)

    /** Bumped by every change of the dialogs, so the screen's state follows them. */
    val revision = keys.revision

    /** Grouping the selected exercises. */
    val creation = RoutineSupersetCreation(keys, repository, host)

    /** The editor of one superset. */
    val editor = RoutineSupersetEditor(keys, repository, host)
}

/**
 * "Superset" in selection mode: two or more selected exercises in no superset open the dialog that names and colours
 * the new superset; members of one superset selected with others add those to it at once
 * ([RoutineSupersetRules.selection]). Grouping ends selection mode.
 */
internal class RoutineSupersetCreation(
    private val keys: RoutineSupersetKeys,
    private val supersets: RoutineSupersetRepository,
    private val host: RoutineDaySupersetHost,
) {
    /**
     * "Superset" or "Add to superset" with the routine exercises [selected] (in the order they were selected) of the
     * day [dayId].
     */
    fun onClick(
        dayId: Long,
        selected: List<Long>,
    ) {
        host.launch {
            val existing = supersets.observeDaySupersets(dayId).first()
            when (val action = RoutineSupersetRules.selection(selected, host.order(dayId), existing)) {
                SupersetSelection.Create -> {
                    keys.openCreate(dayId, selected, CategoryRules.suggestedColor(existing.map { it.color }))
                }

                is SupersetSelection.AddTo -> {
                    val result = supersets.addToRoutineSuperset(action.supersetId, action.exerciseIds)
                    if (result is SupersetWriteResult.Done) host.closeSelection() else host.refused()
                }

                SupersetSelection.None -> {
                    // Nothing to group: the button is not offered then.
                }
            }
        }
    }

    fun onNameChange(name: String) = keys.set(RoutineSupersetKeys.CREATE_NAME, name)

    fun onColorChange(color: Int) = keys.set(RoutineSupersetKeys.CREATE_COLOR, color)

    /** "Create" with the [name] the dialog shows and the chosen colour. */
    fun onConfirm(name: String) {
        val ids = keys.get<LongArray>(RoutineSupersetKeys.CREATE_IDS)?.toList()
        val dayId = keys.get<Long>(RoutineSupersetKeys.CREATE_DAY)
        val color = keys.get<Int>(RoutineSupersetKeys.CREATE_COLOR) ?: CategoryRules.palette.first()
        val settings = SupersetSettings(name, color)
        if (ids == null || dayId == null || !SupersetRules.isValid(settings)) return
        onDismiss()
        host.launch {
            val result = supersets.createRoutineSuperset(dayId, ids, settings)
            if (result is SupersetWriteResult.Done) host.closeSelection() else host.refused()
        }
    }

    fun onDismiss() = keys.clear(RoutineSupersetKeys.CREATE_KEYS)

    /** The dialog; [supersetsOf] gives the supersets of the day the new one is made in. */
    fun ui(supersetsOf: (dayId: Long) -> List<RoutineSuperset>): SupersetCreateUi? {
        val dayId = keys.get<Long>(RoutineSupersetKeys.CREATE_DAY)
        if (keys.get<LongArray>(RoutineSupersetKeys.CREATE_IDS) == null || dayId == null) return null
        val day = supersetsOf(dayId)
        return SupersetCreateUi(
            name = keys.get(RoutineSupersetKeys.CREATE_NAME),
            usedNames = day.map { it.name },
            color = keys.get(RoutineSupersetKeys.CREATE_COLOR) ?: CategoryRules.suggestedColor(day.map { it.color }),
            colors = CategoryRules.palette,
        )
    }
}

/**
 * The editor of one superset of the day, opened by tapping its name: the name, colour and "Rest after a full round"
 * are edited and stored by "Save" (a routine superset has no "Jump between exercises" of its own); removing a member
 * and dissolving are stored at once. A removed member stays in the day, right after the superset; with fewer than two
 * members left the superset dissolves itself and the editor closes.
 */
internal class RoutineSupersetEditor(
    private val keys: RoutineSupersetKeys,
    private val supersets: RoutineSupersetRepository,
    private val host: RoutineDaySupersetHost,
) {
    fun onOpen(supersetId: Long) {
        keys.clear(RoutineSupersetKeys.EDITOR_KEYS)
        keys.set(RoutineSupersetKeys.EDITOR_ID, supersetId)
    }

    fun onNameChange(name: String) = keys.set(RoutineSupersetKeys.EDITOR_NAME, name)

    fun onColorChange(color: Int) = keys.set(RoutineSupersetKeys.EDITOR_COLOR, color)

    fun onRestAfterRoundChange(rest: Boolean) = keys.set(RoutineSupersetKeys.EDITOR_REST_AFTER_ROUND, rest)

    /** "Save": stores the name, colour and option the editor shows. */
    fun onSave(settings: SupersetSettings) {
        val id = keys.get<Long>(RoutineSupersetKeys.EDITOR_ID) ?: return
        if (settings.name.isBlank()) return
        onDismiss()
        host.launch {
            if (supersets.updateRoutineSuperset(id, settings) is SupersetWriteResult.Refused) host.refused()
        }
    }

    /** Takes the routine exercise [routineExerciseId] out of the superset; it stays in the day. */
    fun onRemove(routineExerciseId: Long) {
        val id = keys.get<Long>(RoutineSupersetKeys.EDITOR_ID) ?: return
        host.launch {
            when (val result = supersets.removeFromRoutineSuperset(id, routineExerciseId)) {
                is SupersetWriteResult.Done -> if (result.supersetId == null) onDismiss()
                SupersetWriteResult.Refused -> host.refused()
            }
        }
    }

    /** Dissolves the superset; its exercises and their predefined sets stay. */
    fun onDissolve() {
        val id = keys.get<Long>(RoutineSupersetKeys.EDITOR_ID) ?: return
        onDismiss()
        host.launch { supersets.dissolveRoutineSuperset(id) }
    }

    fun onDismiss() = keys.clear(RoutineSupersetKeys.EDITOR_KEYS)

    fun ui(
        all: List<RoutineSuperset>,
        names: Map<Long, String>,
    ): SupersetEditorUi? {
        val id = keys.get<Long>(RoutineSupersetKeys.EDITOR_ID)
        // Gone (dissolved here or elsewhere): the editor shows nothing.
        val superset = all.firstOrNull { it.id == id } ?: return null
        return SupersetEditorUi(
            superset = superset.label(),
            name = keys.get(RoutineSupersetKeys.EDITOR_NAME) ?: superset.name,
            color = keys.get(RoutineSupersetKeys.EDITOR_COLOR) ?: superset.color,
            jumpBetweenExercises = superset.settings.jumpBetweenExercises,
            restAfterFullRound =
                keys.get(RoutineSupersetKeys.EDITOR_REST_AFTER_ROUND) ?: superset.restAfterFullRound,
            members = superset.routineExerciseIds.map { SupersetMemberUi(it, names[it].orEmpty()) },
            colors = (CategoryRules.palette + superset.color).distinct(),
        )
    }
}

/** The superset as a day's block shows it; its members are routine exercise ids. */
internal fun RoutineSuperset.label() = SupersetLabel(id, name, color, routineExerciseIds)

/** The saved-state keys of the superset dialogs, with a revision bumped on every change. */
internal class RoutineSupersetKeys(
    private val savedState: SavedStateHandle,
) {
    val revision = savedState.getStateFlow(REVISION, 0)

    fun <T> get(key: String): T? = savedState.get<T>(key)

    fun set(
        key: String,
        value: Any?,
    ) {
        savedState[key] = value
        bump()
    }

    fun clear(keys: List<String>) {
        keys.forEach { savedState[it] = null }
        bump()
    }

    fun openCreate(
        dayId: Long,
        ids: List<Long>,
        color: Int,
    ) {
        clear(CREATE_KEYS)
        savedState[CREATE_COLOR] = color
        savedState[CREATE_DAY] = dayId
        set(CREATE_IDS, ids.toLongArray())
    }

    private fun bump() {
        savedState[REVISION] = (savedState.get<Int>(REVISION) ?: 0) + 1
    }

    companion object {
        const val CREATE_IDS = "superset_create_ids"
        const val CREATE_DAY = "superset_create_day"
        const val CREATE_NAME = "superset_create_name"
        const val CREATE_COLOR = "superset_create_color"
        const val EDITOR_ID = "superset_editor_id"
        const val EDITOR_NAME = "superset_editor_name"
        const val EDITOR_COLOR = "superset_editor_color"
        const val EDITOR_REST_AFTER_ROUND = "superset_editor_rest_after_round"
        const val REVISION = "superset_revision"
        val CREATE_KEYS = listOf(CREATE_IDS, CREATE_DAY, CREATE_NAME, CREATE_COLOR)
        val EDITOR_KEYS = listOf(EDITOR_ID, EDITOR_NAME, EDITOR_COLOR, EDITOR_REST_AFTER_ROUND)
    }
}
