package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.MoveReview
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCounting
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutMove
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTransfer
import io.github.tobinstultiens.setsmith.core.domain.model.MoveRefusal
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDaySnapshot
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMovePlan
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMoveResult
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopyPreviousWorkoutUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.MoveWorkoutUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.RemovePlannedSetsUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject

/**
 * What the home screen needs to copy, move and share a workout (LOG-08), to group it into supersets (LOG-11) and to
 * time it (LOG-10, [HomeTimerTools]).
 */
class HomeWorkoutTransfers
    @Inject
    constructor(
        internal val repository: WorkoutTransferRepository,
        internal val copyPrevious: CopyPreviousWorkoutUseCase,
        internal val move: MoveWorkoutUseCase,
        internal val supersets: HomeSupersetTools,
        internal val timer: HomeTimerTools,
        // "Remove planned sets" (EFF-06).
        internal val removePlanned: RemovePlannedSetsUseCase,
    )

/**
 * What the transfers need of [HomeViewModel]: the selected day, a way to select another, and [launch], which runs a
 * block in the ViewModel's scope one at a time with its other writes.
 */
internal class HomeTransferHost(
    val selection: () -> LocalDate,
    val selectDate: (LocalDate) -> Unit,
    val launch: (suspend () -> Unit) -> Unit,
)

/**
 * The copy, move and share part of [HomeViewModel] (LOG-08), kept apart so the ViewModel stays readable. Everything
 * the user has open (the move question with what it states, the share dialog, the message, the copy screen still to
 * open) is kept in [savedState], so it survives rotation and the process being killed; the share request is handed
 * over at once and needs no saving.
 */
internal class HomeTransfers(
    private val savedState: SavedStateHandle,
    private val transfers: HomeWorkoutTransfers,
    private val workouts: WorkoutRepository,
    private val host: HomeTransferHost,
) {
    private val question = MoveQuestion(savedState)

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
            question.state,
        ) { previous, (message, copySource), move ->
            HomeTransferUi(
                previousWorkout = previous,
                message = message?.let(::decodeMessage),
                copySource = copySource?.let(LocalDate::parse),
                move = move,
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
        if (source == host.selection()) {
            show(HomeTransferMessage.SourceIsTarget)
            return
        }
        host.launch {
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
        val target = host.selection()
        host.launch {
            val result = transfers.copyPrevious(target)
            show(
                if (result is WorkoutCopyResult.Copied) {
                    HomeTransferMessage.CopiedPrevious(result.source, SetCounting.count(result.sets))
                } else {
                    HomeTransferMessage.NoPreviousWorkout
                },
            )
        }
    }

    /**
     * The review of "Move workout" (GAP-02) asks to move the workout of [from] to [to], except the sets [kept] the
     * user unticked (none: the whole workout). An empty day takes it at once; a day with a workout or a comment is
     * asked about first, and so is a day with a workout time when the whole workout moves and has one too (the
     * target's is kept, `WorkoutMove.dropsMovedTime`).
     */
    fun onMoveRequested(
        from: LocalDate,
        to: LocalDate,
        kept: Set<Long>,
    ) {
        if (to == from) {
            show(HomeTransferMessage.MoveToSameDay)
            return
        }
        host.launch {
            val plan = transfers.move.plan(from, to, kept)
            when {
                plan.moved.setIds.isEmpty() -> show(HomeTransferMessage.NothingToMove)
                WorkoutMove.needsConfirmation(plan) -> question.ask(plan, changed = false)
                else -> finishMove(plan, transfers.move(plan))
            }
        }
    }

    /** The move was confirmed: moves if both days still hold what the question stated, else asks again. */
    fun onMoveConfirm() {
        val plan = question.plan() ?: return
        host.launch { finishMove(plan, transfers.move(plan)) }
    }

    /** The move question was dismissed: nothing moves. */
    fun onMoveDismiss() = question.close()

    private fun finishMove(
        plan: WorkoutMovePlan,
        result: WorkoutMoveResult,
    ) {
        when {
            result is WorkoutMoveResult.Moved -> {
                question.close()
                host.selectDate(plan.to)
                show(
                    if (plan.isWholeWorkout) {
                        HomeTransferMessage.Moved(plan.from)
                    } else {
                        HomeTransferMessage.MovedSets(plan.from, plan.moved.setCount)
                    },
                )
            }

            // Either day changed: ask again with what is there now, unless nothing is left to move.
            result is WorkoutMoveResult.Changed &&
                result.current.moved.setIds
                    .isNotEmpty()
            -> {
                // The sets left on the day may be gone: the move is whole now, and the question says so (GAP-02).
                val becameWhole = question.becameWhole || MoveReview.becameWhole(plan, result.current)
                question.ask(result.current, changed = true, becameWhole = becameWhole)
            }

            result is WorkoutMoveResult.Refused && result.reason == MoveRefusal.COMMENT_TOO_LONG -> {
                question.ask(plan, changed = false)
            }

            else -> {
                question.close()
                show(HomeTransferMessage.NothingToMove)
            }
        }
    }

    private fun show(message: HomeTransferMessage) {
        savedState[MESSAGE] = encodeMessage(message)
    }

    private companion object {
        const val MESSAGE = "transfer_message"
        const val COPY_SOURCE = "copy_source"
    }
}

/**
 * The open question before a move (LOG-08), in the saved state: the plan it states, field by field, and whether
 * either day [changed][ask] since the user was last asked. [state] follows every ask and close.
 */
internal class MoveQuestion(
    private val savedState: SavedStateHandle,
) {
    val state: Flow<HomeMoveUi?> =
        savedState.getStateFlow(REVISION, 0).map {
            plan()?.let { plan ->
                HomeMoveUi(
                    plan,
                    savedState.get<Boolean>(CHANGED) ?: false,
                    WorkoutMove.refusal(plan),
                    becameWhole,
                )
            }
        }

    /** The open question follows a partial move whose kept sets were deleted, so it is the whole move now. */
    val becameWhole: Boolean get() = plan() != null && savedState.get<Boolean>(BECAME_WHOLE) == true

    fun ask(
        plan: WorkoutMovePlan,
        changed: Boolean,
        becameWhole: Boolean = false,
    ) {
        savedState[TO] = plan.to.toString()
        savedState[IDS] = plan.moved.setIds.toLongArray()
        savedState[TARGET_IDS] = plan.target.setIds.toLongArray()
        savedState[EXERCISES] = intArrayOf(plan.moved.exerciseCount, plan.target.exerciseCount)
        savedState[COMMENT] = plan.moved.comment
        savedState[TARGET_COMMENT] = plan.target.comment
        // The supersets of both days (LOG-11), as the fingerprint the move compares.
        savedState[SUPERSETS] = plan.moved.supersets
        savedState[TARGET_SUPERSETS] = plan.target.supersets
        // The workout times of both days (LOG-10), which the move compares too.
        savedState[TIME] = plan.moved.time?.let(WorkoutTimeCodec::encode)
        savedState[TARGET_TIME] = plan.target.time?.let(WorkoutTimeCodec::encode)
        // The sets that stay on the day (GAP-02); none for the whole workout, and for a question saved before.
        savedState[KEPT] = plan.kept.toLongArray()
        savedState[CHANGED] = changed
        savedState[BECAME_WHOLE] = becameWhole
        // The question is open once this is there, and then all of it is.
        savedState[FROM] = plan.from.toString()
        bump()
    }

    fun close() {
        for (key in KEYS) savedState[key] = null
        savedState[CHANGED] = false
        savedState[BECAME_WHOLE] = false
        bump()
    }

    /** The plan the open question states, or null when none is open. */
    fun plan(): WorkoutMovePlan? {
        val from = savedState.get<String>(FROM) ?: return null
        val exercises = savedState.get<IntArray>(EXERCISES) ?: intArrayOf(0, 0)
        return WorkoutMovePlan(
            from = LocalDate.parse(from),
            to = LocalDate.parse(savedState.get<String>(TO)),
            moved =
                WorkoutDaySnapshot(
                    setIds = savedState.get<LongArray>(IDS)?.toList().orEmpty(),
                    exerciseCount = exercises[0],
                    comment = savedState.get<String>(COMMENT),
                    supersets = savedState.get<String>(SUPERSETS).orEmpty(),
                    time = WorkoutTimeCodec.decode(savedState.get<String>(TIME)),
                ),
            target =
                WorkoutDaySnapshot(
                    setIds = savedState.get<LongArray>(TARGET_IDS)?.toList().orEmpty(),
                    exerciseCount = exercises[1],
                    comment = savedState.get<String>(TARGET_COMMENT),
                    supersets = savedState.get<String>(TARGET_SUPERSETS).orEmpty(),
                    time = WorkoutTimeCodec.decode(savedState.get<String>(TARGET_TIME)),
                ),
            kept = savedState.get<LongArray>(KEPT)?.toList().orEmpty(),
        )
    }

    private fun bump() {
        savedState[REVISION] = (savedState.get<Int>(REVISION) ?: 0) + 1
    }

    private companion object {
        const val FROM = "move_from"
        const val TO = "move_to"
        const val IDS = "move_set_ids"
        const val TARGET_IDS = "move_target_set_ids"
        const val EXERCISES = "move_exercise_counts"
        const val COMMENT = "move_comment"
        const val TARGET_COMMENT = "move_target_comment"
        const val SUPERSETS = "move_supersets"
        const val TARGET_SUPERSETS = "move_target_supersets"
        const val TIME = "move_time"
        const val TARGET_TIME = "move_target_time"
        const val KEPT = "move_kept_set_ids"
        const val CHANGED = "move_changed"
        const val BECAME_WHOLE = "move_became_whole"
        const val REVISION = "move_revision"

        // FROM first: once it is gone the question is closed, whatever else is left.
        val KEYS =
            listOf(
                FROM,
                TO,
                IDS,
                TARGET_IDS,
                EXERCISES,
                COMMENT,
                TARGET_COMMENT,
                SUPERSETS,
                TARGET_SUPERSETS,
                TIME,
                TARGET_TIME,
                KEPT,
            )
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

        is HomeTransferMessage.MovedSets -> {
            listOf("MovedSets", message.from, message.setCount).joinToString(SEPARATOR.toString())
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
    return fixedMessages[parts[0]] ?: decodeDatedMessage(parts)
}

/** The messages without a value, by the name [encodeMessage] gives them. */
private val fixedMessages: Map<String, HomeTransferMessage> =
    listOf(
        HomeTransferMessage.SourceIsTarget,
        HomeTransferMessage.NoPreviousWorkout,
        HomeTransferMessage.MoveToSameDay,
        HomeTransferMessage.NothingToMove,
    ).associateBy(::encodeMessage)

/** A message about a day, with a count for some; null when a part is missing or not readable. */
private fun decodeDatedMessage(parts: List<String>): HomeTransferMessage? {
    val date = parts.getOrNull(1)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
    val count = parts.getOrNull(2)?.toIntOrNull()
    return when (parts[0]) {
        "CopiedPrevious" -> count?.let { HomeTransferMessage.CopiedPrevious(date, it) }
        "SourceEmpty" -> HomeTransferMessage.SourceEmpty(date)
        "Moved" -> HomeTransferMessage.Moved(date)
        "MovedSets" -> count?.let { HomeTransferMessage.MovedSets(date, it) }
        else -> null
    }
}
