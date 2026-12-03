package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutMove
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutShare
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTransfer
import io.github.tobinstultiens.setsmith.core.domain.model.MoveRefusal
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDaySnapshot
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMovePlan
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMoveResult
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import io.github.tobinstultiens.setsmith.core.domain.usecase.BuildWorkoutShareUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopyPreviousWorkoutUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.MoveWorkoutUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** What the home screen needs to copy, move and share a workout (LOG-08). */
class HomeWorkoutTransfers
    @Inject
    constructor(
        internal val repository: WorkoutTransferRepository,
        internal val copyPrevious: CopyPreviousWorkoutUseCase,
        internal val move: MoveWorkoutUseCase,
        internal val share: BuildWorkoutShareUseCase,
    )

/**
 * The copy, move and share part of [HomeViewModel] (LOG-08), kept apart so the ViewModel stays readable. Everything
 * the user has open (the move question with what it states, the share dialog, the message, the copy screen still to
 * open) is kept in [savedState], so it survives rotation and the process being killed; the share request is handed
 * over at once and needs no saving. Writes go through [write], the ViewModel's one-writer-at-a-time lock.
 */
internal class HomeTransfers(
    private val savedState: SavedStateHandle,
    private val scope: CoroutineScope,
    private val transfers: HomeWorkoutTransfers,
    private val workouts: WorkoutRepository,
    private val settings: SettingsRepository,
    private val selection: () -> LocalDate,
    private val selectDate: (LocalDate) -> Unit,
    private val write: (suspend () -> Unit) -> Unit,
) {
    private val shareRequest = MutableStateFlow<WorkoutShare?>(null)

    /** What the home screen shows of it while [date] is selected. */
    fun state(date: LocalDate): Flow<HomeTransferUi> =
        combine(
            transfers.repository.observeWorkoutDates().map { dates ->
                WorkoutTransfer.previousWorkoutDate(dates, date)
            },
            combine(
                savedState.getStateFlow<String?>(MESSAGE, null),
                savedState.getStateFlow<String?>(COPY_SOURCE, null),
                ::Pair,
            ),
            // The move question is read from its keys whenever it was asked or closed.
            savedState.getStateFlow(MOVE_REVISION, 0),
            combine(savedState.getStateFlow(SHARE_OPEN, false), settings.workoutShareOptions, ::Pair),
            shareRequest,
        ) { previous, (message, copySource), _, (shareOpen, options), request ->
            HomeTransferUi(
                previousWorkout = previous,
                message = message?.let(::decodeMessage),
                copySource = copySource?.let(LocalDate::parse),
                move = askedPlan()?.let { plan -> HomeMoveUi(plan, moveChanged(), WorkoutMove.refusal(plan)) },
                share = if (shareOpen) HomeShareUi(options) else null,
                shareRequest = request,
            )
        }

    /** The message was shown. */
    fun onMessageShown() {
        savedState[MESSAGE] = null
    }

    /**
     * The day [source] was picked in the calendar to copy from: opens the copy screen for it, unless it is the
     * selected day itself or has no sets, which the message then says.
     */
    fun onCopySourcePicked(source: LocalDate) {
        if (source == selection()) {
            show(HomeTransferMessage.SourceIsTarget)
            return
        }
        scope.launch {
            if (workouts.observeSetsOn(source).first().isEmpty()) {
                show(HomeTransferMessage.SourceEmpty(source))
            } else {
                savedState[COPY_SOURCE] = source.toString()
            }
        }
    }

    /** The copy screen was opened. */
    fun onCopyScreenOpened() {
        savedState[COPY_SOURCE] = null
    }

    /** "Copy previous workout": copies the latest earlier workout to the selected day in one step. */
    fun onCopyPreviousClick() {
        val target = selection()
        write {
            val result = transfers.copyPrevious(target)
            show(
                if (result is WorkoutCopyResult.Copied) {
                    HomeTransferMessage.CopiedPrevious(result.source, result.sets.size)
                } else {
                    HomeTransferMessage.NoPreviousWorkout
                },
            )
        }
    }

    /**
     * The day [to] was picked to move the selected day's workout to. An empty day takes it at once; a day with a
     * workout or a comment is asked about first.
     */
    fun onMoveTargetPicked(to: LocalDate) {
        val from = selection()
        if (to == from) {
            show(HomeTransferMessage.MoveToSameDay)
            return
        }
        write {
            val plan = transfers.move.plan(from, to)
            when {
                plan.moved.setIds.isEmpty() -> show(HomeTransferMessage.NothingToMove)
                WorkoutMove.needsConfirmation(plan) -> ask(plan, changed = false)
                else -> finishMove(plan, transfers.move(plan))
            }
        }
    }

    /** The move was confirmed: moves if both days still hold what the question stated, else asks again. */
    fun onMoveConfirm() {
        val plan = askedPlan() ?: return
        write { finishMove(plan, transfers.move(plan)) }
    }

    /** The move question was dismissed: nothing moves. */
    fun onMoveDismiss() {
        for (key in MOVE_KEYS) savedState[key] = null
        savedState[MOVE_CHANGED] = false
        bumpMoveRevision()
    }

    private fun bumpMoveRevision() {
        savedState[MOVE_REVISION] = (savedState.get<Int>(MOVE_REVISION) ?: 0) + 1
    }

    private fun finishMove(
        plan: WorkoutMovePlan,
        result: WorkoutMoveResult,
    ) {
        when (result) {
            is WorkoutMoveResult.Moved -> {
                onMoveDismiss()
                selectDate(plan.to)
                show(HomeTransferMessage.Moved(plan.from))
            }

            is WorkoutMoveResult.Changed -> {
                if (result.current.moved.setIds
                        .isEmpty()
                ) {
                    onMoveDismiss()
                    show(HomeTransferMessage.NothingToMove)
                } else {
                    ask(result.current, changed = true)
                }
            }

            is WorkoutMoveResult.Refused -> {
                if (result.reason == MoveRefusal.COMMENT_TOO_LONG) {
                    ask(plan, changed = false)
                } else {
                    onMoveDismiss()
                    show(HomeTransferMessage.NothingToMove)
                }
            }
        }
    }

    private fun ask(
        plan: WorkoutMovePlan,
        changed: Boolean,
    ) {
        savedState[MOVE_TO] = plan.to.toString()
        savedState[MOVE_IDS] = plan.moved.setIds.toLongArray()
        savedState[MOVE_TARGET_IDS] = plan.target.setIds.toLongArray()
        savedState[MOVE_EXERCISES] = intArrayOf(plan.moved.exerciseCount, plan.target.exerciseCount)
        savedState[MOVE_COMMENT] = plan.moved.comment
        savedState[MOVE_TARGET_COMMENT] = plan.target.comment
        savedState[MOVE_CHANGED] = changed
        // The question is open once this is there, and then all of it is.
        savedState[MOVE_FROM] = plan.from.toString()
        bumpMoveRevision()
    }

    private fun askedPlan(): WorkoutMovePlan? {
        val from = savedState.get<String>(MOVE_FROM) ?: return null
        val exercises = savedState.get<IntArray>(MOVE_EXERCISES) ?: intArrayOf(0, 0)
        return WorkoutMovePlan(
            from = LocalDate.parse(from),
            to = LocalDate.parse(savedState.get<String>(MOVE_TO)),
            moved =
                WorkoutDaySnapshot(
                    setIds = savedState.get<LongArray>(MOVE_IDS)?.toList().orEmpty(),
                    exerciseCount = exercises[0],
                    comment = savedState.get<String>(MOVE_COMMENT),
                ),
            target =
                WorkoutDaySnapshot(
                    setIds = savedState.get<LongArray>(MOVE_TARGET_IDS)?.toList().orEmpty(),
                    exerciseCount = exercises[1],
                    comment = savedState.get<String>(MOVE_TARGET_COMMENT),
                ),
        )
    }

    private fun moveChanged(): Boolean = savedState.get<Boolean>(MOVE_CHANGED) ?: false

    /** "Share workout": opens the dialog with the share options. */
    fun onShareClick() {
        savedState[SHARE_OPEN] = true
    }

    /** An option in the share dialog was switched; it is remembered for the next share. */
    fun onShareOptionsChange(options: WorkoutShareOptions) {
        scope.launch { settings.setWorkoutShareOptions(options) }
    }

    fun onShareDismiss() {
        savedState[SHARE_OPEN] = false
    }

    /** "Share" in the dialog: the selected day's workout with the [options] the dialog showed, for the share sheet. */
    fun onShareConfirm(options: WorkoutShareOptions) {
        val date = selection()
        savedState[SHARE_OPEN] = false
        scope.launch { shareRequest.value = transfers.share(date, options) }
    }

    /** The shared workout was handed to the share sheet. */
    fun onShareRequestShown() {
        shareRequest.value = null
    }

    private fun show(message: HomeTransferMessage) {
        savedState[MESSAGE] = encodeMessage(message)
    }

    private companion object {
        const val MESSAGE = "transfer_message"
        const val COPY_SOURCE = "copy_source"
        const val MOVE_FROM = "move_from"
        const val MOVE_TO = "move_to"
        const val MOVE_IDS = "move_set_ids"
        const val MOVE_TARGET_IDS = "move_target_set_ids"
        const val MOVE_EXERCISES = "move_exercise_counts"
        const val MOVE_COMMENT = "move_comment"
        const val MOVE_TARGET_COMMENT = "move_target_comment"
        const val MOVE_CHANGED = "move_changed"
        const val MOVE_REVISION = "move_revision"
        const val SHARE_OPEN = "share_open"

        // MOVE_FROM first: once it is gone the question is closed, whatever else is left.
        val MOVE_KEYS =
            listOf(MOVE_FROM, MOVE_TO, MOVE_IDS, MOVE_TARGET_IDS, MOVE_EXERCISES, MOVE_COMMENT, MOVE_TARGET_COMMENT)
    }
}

private const val SEPARATOR = '|'

/** A message as one saved-state string: its kind, then its date and count where it has them. */
internal fun encodeMessage(message: HomeTransferMessage): String =
    when (message) {
        is HomeTransferMessage.CopiedPrevious -> {
            listOf("CopiedPrevious", message.source, message.setCount).joinToString(SEPARATOR.toString())
        }

        is HomeTransferMessage.SourceEmpty -> {
            "SourceEmpty$SEPARATOR${message.source}"
        }

        is HomeTransferMessage.Moved -> {
            "Moved$SEPARATOR${message.from}"
        }

        HomeTransferMessage.SourceIsTarget -> {
            "SourceIsTarget"
        }

        HomeTransferMessage.NoPreviousWorkout -> {
            "NoPreviousWorkout"
        }

        HomeTransferMessage.MoveToSameDay -> {
            "MoveToSameDay"
        }

        HomeTransferMessage.NothingToMove -> {
            "NothingToMove"
        }
    }

/** The message [text] stands for; null for a string this version did not write. */
internal fun decodeMessage(text: String): HomeTransferMessage? {
    val parts = text.split(SEPARATOR)
    val date = parts.getOrNull(1)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    return when (parts[0]) {
        "CopiedPrevious" -> {
            date?.let { source ->
                parts.getOrNull(2)?.toIntOrNull()?.let { HomeTransferMessage.CopiedPrevious(source, it) }
            }
        }

        "SourceEmpty" -> {
            date?.let(HomeTransferMessage::SourceEmpty)
        }

        "Moved" -> {
            date?.let(HomeTransferMessage::Moved)
        }

        "SourceIsTarget" -> {
            HomeTransferMessage.SourceIsTarget
        }

        "NoPreviousWorkout" -> {
            HomeTransferMessage.NoPreviousWorkout
        }

        "MoveToSameDay" -> {
            HomeTransferMessage.MoveToSameDay
        }

        "NothingToMove" -> {
            HomeTransferMessage.NothingToMove
        }

        else -> {
            null
        }
    }
}
