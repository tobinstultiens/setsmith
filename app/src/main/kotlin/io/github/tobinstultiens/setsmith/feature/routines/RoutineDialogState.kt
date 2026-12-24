package io.github.tobinstultiens.setsmith.feature.routines

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineContents
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/** The dialogs, notices and modes of the routine screen as saved in the [SavedStateHandle]. */
internal data class RoutineDialogs(
    val isEditing: Boolean,
    val draft: RoutineDraftUi?,
    val dayName: DayNameUi?,
    val dayDeletion: DayDeletionUi?,
    val deletion: RoutineDeletionUi?,
    val movingId: Long?,
    val copyingDayId: Long?,
    val dayCopy: DayCopyUi?,
    val addedFromWorkout: Int?,
    val copyFailed: Boolean,
    val supersetRefused: Boolean,
    val logWarning: LogWarningUi?,
    val openLogDayId: Long?,
)

/**
 * Holds the open dialogs of the routine screen (name and notes of a routine or a new one, the name of a day, the
 * confirmations and the question before "Log all") in the [SavedStateHandle], so they survive rotation and the app
 * being killed, and combines them into [dialogs].
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class RoutineDialogState(
    private val savedState: SavedStateHandle,
    routines: RoutineRepository,
    shownId: Flow<Long?>,
    dayNames: () -> Map<Long, String>,
) {
    val newDraft = RoutineDraftHolder(savedState, prefix = "new")
    val editDraft = RoutineDraftHolder(savedState, prefix = "edit")
    val dayDraft = DayDraftHolder(savedState)

    /** The day being renamed, or null while a day is added. */
    val dayTarget: Long? get() = savedState.get<Long>(KEY_DAY_TARGET)

    fun openNew() {
        if (!newDraft.isOpen) newDraft.open(name = "", notes = "")
    }

    fun openEdit(
        name: String,
        notes: String,
    ) {
        if (!editDraft.isOpen) editDraft.open(name, notes)
    }

    /** The routine dialog that is open: the new routine's, else the one that edits the routine shown. */
    fun activeDraft(): RoutineDraftHolder = if (newDraft.isOpen) newDraft else editDraft

    fun openDayName(
        dayId: Long?,
        name: String,
    ) {
        if (dayDraft.name != null) return
        savedState[KEY_DAY_TARGET] = dayId
        dayDraft.open(name)
    }

    fun closeDayName() {
        dayDraft.close()
        savedState[KEY_DAY_TARGET] = null
    }

    private val allRoutines = routines.observeRoutines().map { all -> all.map { it.routine } }

    private val draft: Flow<RoutineDraftUi?> =
        combine(
            newDraft.ui(NEW_ROUTINE_ID, allRoutines),
            shownId.flatMapLatest { id -> editDraft.ui(id ?: NEW_ROUTINE_ID, allRoutines) },
        ) { new, edit -> new ?: edit }

    private val dayName: Flow<DayNameUi?> =
        combine(dayDraft.ui, savedState.getStateFlow<Long?>(KEY_DAY_TARGET, null)) { draft, target ->
            draft?.let { DayNameUi(target, it) }
        }

    private val dayDeletion: Flow<DayDeletionUi?> =
        combine(
            savedState.getStateFlow<Long?>(RoutineViewModel.KEY_DAY_DELETION_ID, null),
            savedState.getStateFlow<Int?>(RoutineViewModel.KEY_DAY_DELETION, null),
            savedState.getStateFlow(RoutineViewModel.KEY_DAY_DELETION_CHANGED, false),
        ) { id, count, changed ->
            if (id == null || count == null) null else DayDeletionUi(id, dayNames()[id].orEmpty(), count, changed)
        }

    private val deletion: Flow<RoutineDeletionUi?> =
        combine(
            savedState.getStateFlow<IntArray?>(RoutineViewModel.KEY_DELETION, null),
            savedState.getStateFlow(RoutineViewModel.KEY_DELETION_CHANGED, false),
        ) { counts, changed -> counts?.let { RoutineDeletionUi(RoutineContents(it[0], it[1]), changed) } }

    private val log: Flow<Pair<LogWarningUi?, Long?>> =
        combine(
            savedState.getStateFlow<LongArray?>(RoutineViewModel.KEY_LOG_WARNING, null),
            savedState.getStateFlow<Long?>(RoutineViewModel.KEY_OPEN_LOG, null),
        ) { warning, open -> warning?.let { LogWarningUi(it[0], it[1].toInt()) } to open }

    private val notices: Flow<Triple<Int?, Boolean, Boolean>> =
        combine(
            savedState.getStateFlow<Int?>(RoutineViewModel.KEY_ADDED, null),
            savedState.getStateFlow(RoutineViewModel.KEY_COPY_FAILED, false),
            savedState.getStateFlow(RoutineViewModel.KEY_SUPERSET_REFUSED, false),
            ::Triple,
        )

    private val copying: Flow<Pair<Long?, DayCopyUi?>> =
        combine(
            savedState.getStateFlow<Long?>(RoutineViewModel.KEY_COPYING_DAY, null),
            savedState.getStateFlow<Array<String>?>(RoutineViewModel.KEY_DAY_COPIED, null),
            savedState.getStateFlow(RoutineViewModel.KEY_DAY_COPY_FAILED, false),
        ) { dayId, copied, failed ->
            val result = copied?.let { DayCopyUi.Copied(dayName = it[0], routineName = it[1]) }
            dayId to (result ?: DayCopyUi.Failed.takeIf { failed })
        }

    val dialogs: Flow<RoutineDialogs> =
        combine(
            combine(
                savedState.getStateFlow(RoutineViewModel.KEY_EDITING, false),
                savedState.getStateFlow<Long?>(RoutineViewModel.KEY_MOVING, null),
                notices,
                log,
                copying,
                ::Modes,
            ),
            draft,
            dayName,
            dayDeletion,
            deletion,
        ) { first, draft, dayName, dayDeletion, deletion ->
            RoutineDialogs(
                isEditing = first.editing,
                draft = draft,
                dayName = dayName,
                dayDeletion = dayDeletion,
                deletion = deletion,
                movingId = first.moving,
                copyingDayId = first.copying.first,
                dayCopy = first.copying.second,
                addedFromWorkout = first.notices.first,
                copyFailed = first.notices.second,
                supersetRefused = first.notices.third,
                logWarning = first.log.first,
                openLogDayId = first.log.second,
            )
        }

    private data class Modes(
        val editing: Boolean,
        val moving: Long?,
        val notices: Triple<Int?, Boolean, Boolean>,
        val log: Pair<LogWarningUi?, Long?>,
        val copying: Pair<Long?, DayCopyUi?>,
    )

    private companion object {
        const val KEY_DAY_TARGET = "dayTarget"
        const val NEW_ROUTINE_ID = 0L
    }
}
