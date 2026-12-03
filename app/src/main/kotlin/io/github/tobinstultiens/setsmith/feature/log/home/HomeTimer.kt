package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.usecase.RestartWorkoutTimerUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveWorkoutTimeUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.StartWorkoutTimerUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.StopWorkoutTimerUseCase
import io.github.tobinstultiens.setsmith.shared.NotificationPermissionPrompt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** What the home screen needs for the workout timer (LOG-10). */
class HomeTimerTools
    @Inject
    constructor(
        internal val times: WorkoutTimeRepository,
        internal val start: StartWorkoutTimerUseCase,
        internal val stop: StopWorkoutTimerUseCase,
        internal val save: SaveWorkoutTimeUseCase,
        internal val restart: RestartWorkoutTimerUseCase,
        internal val permission: NotificationPermissionPrompt,
        internal val clock: Clock,
    )

/**
 * What the timer needs of [HomeViewModel]: the selected day, a way to select another, and [launch], which runs a
 * block in the ViewModel's scope one at a time with its other writes.
 */
internal class HomeTimerHost(
    val selection: () -> LocalDate,
    val selectDate: (LocalDate) -> Unit,
    val launch: (suspend () -> Unit) -> Unit,
)

/**
 * The workout timer part of [HomeViewModel] (LOG-10). The stored start is the truth: this starts, stops and corrects
 * records through the use cases and never counts anything itself. Everything the user has open (the hand-entry
 * dialog with the times typed, a question to confirm, the notification permission step, a message) is kept in the
 * saved state, so it survives rotation and the process being killed. Every write is checked against what the user
 * saw, so a timer stopped meanwhile from the notification is not overwritten.
 */
internal class HomeTimer(
    savedState: SavedStateHandle,
    private val tools: HomeTimerTools,
    private val settings: SettingsRepository,
    private val host: HomeTimerHost,
) {
    private val store = TimerStore(savedState)

    /** The notification permission step, offered after the user starts a timer. */
    val permission = TimerPermission(store, tools.permission)

    /** The hand-entry dialog. */
    val entry = TimerEntry(store, tools, host)

    /** Start, resume, restart and clear, and the questions they ask first. */
    val questions = TimerQuestions(store, tools, host, entry, permission)

    /** What the screen shows of the timer while [date] is selected, with [today] as the clock says. */
    fun state(
        date: LocalDate,
        today: Flow<LocalDate>,
    ): Flow<HomeTimerUi> =
        combine(
            today,
            tools.times.observeWorkoutTime(date),
            tools.times.observeRunningWorkoutTimes(),
            combine(settings.workoutTimerOptions, settings.markSetsComplete, ::Pair),
            combine(store.revision, store.selectedAsToday, ::Pair),
        ) { today, time, running, (options, markSetsComplete), (_, selectedAsToday) ->
            HomeTimerUi(
                date = date,
                today = today,
                time = time,
                otherRunning = running.firstOrNull { it.date != date },
                options = options,
                markSetsComplete = markSetsComplete,
                todayIsNow = today.takeIf { selectedAsToday && date != today },
                entry = entry.current(),
                question = store.question(),
                permission = permission.current(),
                message = store.message(),
            )
        }

    /** A day was selected; [isToday] is whether it is today, for "today is now …" once the date changes. */
    fun onDaySelected(isToday: Boolean) = store.setSelectedAsToday(isToday)

    /** Closes the dialog and the question: another day was selected, and they belong to the day they were opened on. */
    fun closeAll() {
        entry.onDismiss()
        store.closeQuestion()
    }

    /** The "today is now …" notice was dismissed without going to today. */
    fun onTodayNoticeDismiss() = store.setSelectedAsToday(false)

    /** "Stop" on the selected day's running timer: stops it now, as the notification's "Stop" does. */
    fun onStopClick() {
        val date = host.selection()
        host.launch { if (!tools.stop(date)) store.show(TimerMessage.CHANGED) }
    }

    /** "Start automatically with the first set": also the moment to ask for the notification permission once. */
    fun onAutoStartChange(on: Boolean) {
        host.launch {
            setOptions { it.copy(autoStart = on) }
            if (on) permission.offer()
        }
    }

    /** "Stop automatically when all sets are ticked" (works while "Mark sets complete" is on). */
    fun onAutoStopChange(on: Boolean) {
        host.launch { setOptions { it.copy(autoStop = on) } }
    }

    private suspend fun setOptions(change: (WorkoutTimerOptions) -> WorkoutTimerOptions) {
        settings.setWorkoutTimerOptions(change(settings.workoutTimerOptions.first()))
    }

    /** The message was shown. */
    fun onMessageShown() = store.show(null)
}

/**
 * The timer's part of the saved state: what is open and the message. Every change bumps [revision], from which the
 * screen state is read again.
 */
internal class TimerStore(
    val savedState: SavedStateHandle,
) {
    val revision: StateFlow<Int> = savedState.getStateFlow(REVISION, 0)

    // Whether the selected day was today when it was selected; a cold start opens today.
    val selectedAsToday: StateFlow<Boolean> = savedState.getStateFlow(SELECTED_AS_TODAY, true)

    fun setSelectedAsToday(isToday: Boolean) {
        savedState[SELECTED_AS_TODAY] = isToday
    }

    fun message(): TimerMessage? =
        savedState.get<String>(MESSAGE)?.let { name ->
            TimerMessage.entries.firstOrNull {
                it.name ==
                    name
            }
        }

    fun show(message: TimerMessage?) = set(MESSAGE, message?.name)

    fun ask(question: TimerQuestion) {
        val (kind, time) =
            when (question) {
                is TimerQuestion.Clear -> CLEAR to question.time
                is TimerQuestion.Resume -> RESUME to question.time
                is TimerQuestion.Restart -> RESTART to question.time
                is TimerQuestion.OtherRunning -> OTHER to question.other
            }
        savedState[QUESTION_TIME] = WorkoutTimeCodec.encode(time)
        set(QUESTION, kind)
    }

    fun question(): TimerQuestion? {
        val time = WorkoutTimeCodec.decode(savedState.get<String>(QUESTION_TIME)) ?: return null
        return when (savedState.get<String>(QUESTION)) {
            CLEAR -> TimerQuestion.Clear(time)
            RESUME -> TimerQuestion.Resume(time)
            RESTART -> TimerQuestion.Restart(time)
            OTHER -> TimerQuestion.OtherRunning(time)
            else -> null
        }
    }

    fun closeQuestion() {
        savedState[QUESTION_TIME] = null
        set(QUESTION, null)
    }

    /** Sets [key] to [value] and bumps [revision]. */
    fun set(
        key: String,
        value: Any?,
    ) {
        savedState[key] = value
        savedState[REVISION] = revision.value + 1
    }

    private companion object {
        const val REVISION = "timer_revision"
        const val SELECTED_AS_TODAY = "timer_selected_as_today"
        const val QUESTION = "timer_question"
        const val QUESTION_TIME = "timer_question_time"
        const val MESSAGE = "timer_message"
        const val CLEAR = "clear"
        const val RESUME = "resume"
        const val RESTART = "restart"
        const val OTHER = "other_running"
    }
}

/**
 * Asks for the notification permission once (Android 13+): after the user starts a timer (or turns on auto-start),
 * a short reason first ([TimerPermissionStep.REASON]), then the system's question ([TimerPermissionStep.REQUEST]).
 * Refused or not, it is not asked again; the timer works the same without a notification.
 */
internal class TimerPermission(
    private val store: TimerStore,
    private val prompt: NotificationPermissionPrompt,
) {
    fun current(): TimerPermissionStep? =
        store.savedState.get<String>(KEY)?.let { name -> TimerPermissionStep.entries.firstOrNull { it.name == name } }

    /** Shows the reason if the permission was never asked for and is not granted. */
    fun offer() {
        if (prompt.shouldAsk()) store.set(KEY, TimerPermissionStep.REASON.name)
    }

    /** "Continue" after the reason: the system's question follows. */
    fun onContinue() {
        prompt.markAsked()
        store.set(KEY, TimerPermissionStep.REQUEST.name)
    }

    /** "Not now" after the reason. */
    fun onNotNow() {
        prompt.markAsked()
        store.set(KEY, null)
    }

    /** The system's question was shown; its answer needs nothing more here (the notification follows it). */
    fun onRequestShown() = store.set(KEY, null)

    private companion object {
        const val KEY = "timer_permission"
    }
}
