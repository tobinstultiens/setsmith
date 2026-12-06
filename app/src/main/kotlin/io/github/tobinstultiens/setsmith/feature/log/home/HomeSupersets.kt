package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCounting
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetSelection
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.repository.SupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopySupersetUseCase
import io.github.tobinstultiens.setsmith.shared.SupersetCreateUi
import io.github.tobinstultiens.setsmith.shared.SupersetEditorUi
import io.github.tobinstultiens.setsmith.shared.SupersetLabel
import io.github.tobinstultiens.setsmith.shared.SupersetMemberUi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject

/** How many supersets of earlier workouts "Copy superset" lists. */
internal const val RECENT_SUPERSETS = 20

/** What the home screen needs for supersets (LOG-11). */
class HomeSupersetTools
    @Inject
    constructor(
        internal val repository: SupersetRepository,
        internal val copy: CopySupersetUseCase,
    )

/**
 * What the superset part needs of [HomeViewModel]: the selected day, [launch] (a block run one at a time with the
 * ViewModel's other writes) and [closeSelection] (ends selection mode after the selected exercises were grouped).
 */
internal class HomeSupersetHost(
    val selection: () -> LocalDate,
    val launch: (suspend () -> Unit) -> Unit,
    val closeSelection: () -> Unit,
)

/**
 * The superset part of [HomeViewModel] (LOG-11): creating a superset from the selection, its editor, "Copy superset"
 * and the message of the last change. Every open dialog with what was typed in it is kept in [savedState], so it
 * survives rotation and the process being killed; [state] follows every change through a revision number.
 */
internal class HomeSupersets(
    private val savedState: SavedStateHandle,
    private val tools: HomeSupersetTools,
    private val workouts: WorkoutRepository,
    private val host: HomeSupersetHost,
) {
    private val keys = HomeSupersetKeys(savedState)

    /** Grouping the selected exercises. */
    val creation = SupersetCreation(keys, tools.repository, workouts, host)

    /** The editor of one superset. */
    val editor = SupersetEditor(keys, tools.repository, host)

    /** "Copy superset". */
    val copy = SupersetCopy(keys, tools.copy, host)

    /** The supersets of [date], observed for the rest of the screen. */
    fun supersetsOn(date: LocalDate): Flow<List<Superset>> = tools.repository.observeSupersetsOn(date)

    /** What the dialogs show while [date] is selected, with [daySupersets] its supersets and [allExercises] for names. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun state(
        date: LocalDate,
        daySupersets: Flow<List<Superset>>,
        allExercises: Flow<List<Exercise>>,
    ): Flow<HomeSupersetUi> {
        val recent =
            savedState.getStateFlow(HomeSupersetKeys.COPY_OPEN, false).flatMapLatest { open ->
                if (open) tools.repository.observeRecentSupersets(date, RECENT_SUPERSETS) else flowOf(null)
            }
        return combine(daySupersets, allExercises, recent, keys.revision) { day, exercises, recentSupersets, _ ->
            val names = exercises.associate { it.id to it.name }
            HomeSupersetUi(
                create = creation.ui(day),
                editor = editor.ui(day, names),
                copyList =
                    recentSupersets?.let { list ->
                        CopySupersetListUi(list.map { CopySupersetEntryUi(it, it.exerciseIds.mapNotNull(names::get)) })
                    },
                message = keys.message(),
            )
        }
    }

    /** The message was shown. */
    fun onMessageShown() = keys.setMessage(null)

    /** Closes every superset dialog (the day changed). */
    fun closeAll() {
        creation.onDismiss()
        editor.onDismiss()
        copy.onDismiss()
    }
}

/**
 * "Superset" in selection mode: two or more selected exercises in no superset open the dialog that names and colours
 * the new superset; members of one superset selected with others add those to it at once
 * ([SupersetRules.selection]). Grouping ends selection mode.
 */
internal class SupersetCreation(
    private val keys: HomeSupersetKeys,
    private val supersets: SupersetRepository,
    private val workouts: WorkoutRepository,
    private val host: HomeSupersetHost,
) {
    /** "Superset" or "Add to superset" with the exercises [selected] (in the order they were selected). */
    fun onClick(selected: List<Long>) {
        val date = host.selection()
        host.launch {
            val day = WorkoutOrder.exerciseIds(workouts.observeSetsOn(date).first())
            val existing = supersets.observeSupersetsOn(date).first()
            when (val action = SupersetRules.selection(selected, day, existing)) {
                SupersetSelection.Create -> {
                    keys.openCreate(selected, SupersetRules.suggestedColor(existing))
                }

                is SupersetSelection.AddTo -> {
                    if (supersets.addToSuperset(action.supersetId, action.exerciseIds) is SupersetWriteResult.Done) {
                        host.closeSelection()
                    } else {
                        keys.setMessage(SupersetMessage.Refused)
                    }
                }

                SupersetSelection.None -> {
                    // Nothing to group: the button is not offered then.
                }
            }
        }
    }

    fun onNameChange(name: String) = keys.set(HomeSupersetKeys.CREATE_NAME, name)

    fun onColorChange(color: Int) = keys.set(HomeSupersetKeys.CREATE_COLOR, color)

    /** "Create" with the [name] the dialog shows and the chosen colour. */
    fun onConfirm(name: String) {
        val ids = keys.get<LongArray>(HomeSupersetKeys.CREATE_IDS)?.toList() ?: return
        val color = keys.get<Int>(HomeSupersetKeys.CREATE_COLOR) ?: CategoryRules.palette.first()
        val settings = SupersetSettings(name, color)
        if (!SupersetRules.isValid(settings)) return
        val date = host.selection()
        onDismiss()
        host.launch {
            if (supersets.createSuperset(date, ids, settings) is SupersetWriteResult.Done) {
                host.closeSelection()
            } else {
                keys.setMessage(SupersetMessage.Refused)
            }
        }
    }

    fun onDismiss() = keys.clear(HomeSupersetKeys.CREATE_KEYS)

    fun ui(day: List<Superset>): SupersetCreateUi? {
        if (keys.get<LongArray>(HomeSupersetKeys.CREATE_IDS) == null) return null
        return SupersetCreateUi(
            name = keys.get(HomeSupersetKeys.CREATE_NAME),
            usedNames = day.map { it.name },
            color = keys.get(HomeSupersetKeys.CREATE_COLOR) ?: SupersetRules.suggestedColor(day),
            colors = CategoryRules.palette,
        )
    }
}

/**
 * The editor of one superset, opened by tapping its name on the home screen: the name, colour, "Jump between
 * exercises" and "Rest after a full round" (TLS-01) are edited and stored by "Save"; removing a member and dissolving are stored at once. A removed member
 * stays in the day, right after the superset; with fewer than two members left the superset dissolves itself and the
 * editor closes.
 */
internal class SupersetEditor(
    private val keys: HomeSupersetKeys,
    private val supersets: SupersetRepository,
    private val host: HomeSupersetHost,
) {
    fun onOpen(supersetId: Long) {
        keys.clear(HomeSupersetKeys.EDITOR_KEYS)
        keys.set(HomeSupersetKeys.EDITOR_ID, supersetId)
    }

    fun onNameChange(name: String) = keys.set(HomeSupersetKeys.EDITOR_NAME, name)

    fun onColorChange(color: Int) = keys.set(HomeSupersetKeys.EDITOR_COLOR, color)

    fun onJumpChange(jump: Boolean) = keys.set(HomeSupersetKeys.EDITOR_JUMP, jump)

    fun onRestAfterRoundChange(rest: Boolean) = keys.set(HomeSupersetKeys.EDITOR_REST_AFTER_ROUND, rest)

    /** "Save": stores the name, colour and options the editor shows. */
    fun onSave(settings: SupersetSettings) {
        val id = keys.get<Long>(HomeSupersetKeys.EDITOR_ID) ?: return
        if (settings.name.isBlank()) return
        onDismiss()
        host.launch {
            if (supersets.updateSuperset(id, settings) is SupersetWriteResult.Refused) {
                keys.setMessage(SupersetMessage.Refused)
            }
        }
    }

    /** Takes [exerciseId] out of the superset; it stays in the day. */
    fun onRemove(exerciseId: Long) {
        val id = keys.get<Long>(HomeSupersetKeys.EDITOR_ID) ?: return
        host.launch {
            when (val result = supersets.removeFromSuperset(id, exerciseId)) {
                is SupersetWriteResult.Done -> if (result.supersetId == null) onDismiss()
                SupersetWriteResult.Refused -> keys.setMessage(SupersetMessage.Refused)
            }
        }
    }

    /** Dissolves the superset; its exercises and their sets stay. */
    fun onDissolve() {
        val id = keys.get<Long>(HomeSupersetKeys.EDITOR_ID) ?: return
        onDismiss()
        host.launch { supersets.dissolveSuperset(id) }
    }

    fun onDismiss() = keys.clear(HomeSupersetKeys.EDITOR_KEYS)

    fun ui(
        day: List<Superset>,
        names: Map<Long, String>,
    ): SupersetEditorUi? {
        val id = keys.get<Long>(HomeSupersetKeys.EDITOR_ID)
        // Gone (dissolved here or elsewhere): the editor shows nothing.
        val superset = day.firstOrNull { it.id == id } ?: return null
        return SupersetEditorUi(
            superset = SupersetLabel.of(superset),
            name = keys.get(HomeSupersetKeys.EDITOR_NAME) ?: superset.name,
            color = keys.get(HomeSupersetKeys.EDITOR_COLOR) ?: superset.color,
            jumpBetweenExercises = keys.get(HomeSupersetKeys.EDITOR_JUMP) ?: superset.jumpBetweenExercises,
            restAfterFullRound = keys.get(HomeSupersetKeys.EDITOR_REST_AFTER_ROUND) ?: superset.restAfterFullRound,
            members = superset.exerciseIds.map { SupersetMemberUi(it, names[it].orEmpty()) },
            colors = (CategoryRules.palette + superset.color).distinct(),
        )
    }
}

/**
 * "Copy superset": lists the supersets of the latest workouts before the selected day ([RECENT_SUPERSETS], newest
 * first) and adds the chosen one to the selected day with its exercises and their sets, as a superset
 * ([CopySupersetUseCase]).
 */
internal class SupersetCopy(
    private val keys: HomeSupersetKeys,
    private val copy: CopySupersetUseCase,
    private val host: HomeSupersetHost,
) {
    fun onOpen() = keys.set(HomeSupersetKeys.COPY_OPEN, true)

    fun onPick(superset: Superset) {
        val target = host.selection()
        onDismiss()
        host.launch {
            val message =
                when (val result = copy(SupersetCopyRequest(superset, target))) {
                    is WorkoutCopyResult.Copied -> SupersetMessage.Copied(SetCounting.count(result.sets))
                    WorkoutCopyResult.SourceChanged -> SupersetMessage.CopyChanged
                    else -> SupersetMessage.NothingToCopy
                }
            keys.setMessage(message)
        }
    }

    fun onDismiss() = keys.set(HomeSupersetKeys.COPY_OPEN, false)
}

/** The saved-state keys of the superset dialogs, with a revision bumped on every change. */
internal class HomeSupersetKeys(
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

    private fun bump() {
        savedState[REVISION] = (savedState.get<Int>(REVISION) ?: 0) + 1
    }

    fun openCreate(
        ids: List<Long>,
        color: Int,
    ) {
        clear(CREATE_KEYS)
        savedState[CREATE_COLOR] = color
        set(CREATE_IDS, ids.toLongArray())
    }

    fun message(): SupersetMessage? =
        when (val text = savedState.get<String>(MESSAGE)) {
            null -> null
            "CopyChanged" -> SupersetMessage.CopyChanged
            "NothingToCopy" -> SupersetMessage.NothingToCopy
            "Refused" -> SupersetMessage.Refused
            else -> text.removePrefix("Copied|").toIntOrNull()?.let(SupersetMessage::Copied)
        }

    fun setMessage(message: SupersetMessage?) =
        set(
            MESSAGE,
            when (message) {
                null -> null
                is SupersetMessage.Copied -> "Copied|${message.setCount}"
                SupersetMessage.CopyChanged -> "CopyChanged"
                SupersetMessage.NothingToCopy -> "NothingToCopy"
                SupersetMessage.Refused -> "Refused"
            },
        )

    companion object {
        const val CREATE_IDS = "superset_create_ids"
        const val CREATE_NAME = "superset_create_name"
        const val CREATE_COLOR = "superset_create_color"
        const val EDITOR_ID = "superset_editor_id"
        const val EDITOR_NAME = "superset_editor_name"
        const val EDITOR_COLOR = "superset_editor_color"
        const val EDITOR_JUMP = "superset_editor_jump"
        const val EDITOR_REST_AFTER_ROUND = "superset_editor_rest_after_round"
        const val COPY_OPEN = "superset_copy_open"
        const val MESSAGE = "superset_message"
        const val REVISION = "superset_revision"
        val CREATE_KEYS = listOf(CREATE_IDS, CREATE_NAME, CREATE_COLOR)
        val EDITOR_KEYS = listOf(EDITOR_ID, EDITOR_NAME, EDITOR_COLOR, EDITOR_JUMP, EDITOR_REST_AFTER_ROUND)
    }
}
