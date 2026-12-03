package io.github.tobinstultiens.setsmith.feature.log.home

import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTimeEntry
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTimeEntryResult
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTimeRules
import io.github.tobinstultiens.setsmith.core.domain.model.TimerStart
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTimeWrite
import io.github.tobinstultiens.setsmith.core.domain.usecase.TimerRestart
import io.github.tobinstultiens.setsmith.core.domain.usecase.WorkoutTimeEntryOutcome
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime

/**
 * Starting today's timer, and resuming, restarting or clearing a record, each after the question it asks first
 * (LOG-10). Nothing is written before the user confirms, and the write is checked against the record the question
 * stated: when it changed meanwhile nothing happens and a message says so.
 */
internal class TimerQuestions(
    private val store: TimerStore,
    private val tools: HomeTimerTools,
    private val host: HomeTimerHost,
    private val entry: TimerEntry,
    private val permission: TimerPermission,
) {
    /**
     * "Start": starts today's timer now. When another day's timer runs, asks first what to do with it (only one
     * timer runs at a time); the write refuses a second one in any case.
     */
    fun onStartClick() {
        host.launch {
            val today = LocalDate.now(tools.clock)
            val other =
                tools.times
                    .observeRunningWorkoutTimes()
                    .first()
                    .firstOrNull { it.date != today }
            if (other != null) {
                store.ask(TimerQuestion.OtherRunning(other))
            } else {
                started(tools.start(stopRunning = false))
            }
        }
    }

    /** "Clear times": asks before the selected day's start and end are deleted. */
    fun onClearClick() = askAbout(TimerQuestion::Clear)

    /** "Resume": asks before today's finished timer runs on from its start. */
    fun onResumeClick() = askAbout(TimerQuestion::Resume)

    /** "Restart": asks before today's finished timer starts again from now, replacing its times. */
    fun onRestartClick() = askAbout(TimerQuestion::Restart)

    /** The open question was confirmed: does what it asked, if the record is still what it stated. */
    fun onConfirm() {
        val question = store.question() ?: return
        store.closeQuestion()
        host.launch {
            when (question) {
                is TimerQuestion.Clear -> {
                    if (!tools.times.deleteWorkoutTime(question.time.date, question.time)) {
                        store.show(TimerMessage.CHANGED)
                    }
                }

                is TimerQuestion.Resume -> {
                    restarted(tools.restart(question.time, TimerRestart.RESUME))
                }

                is TimerQuestion.Restart -> {
                    restarted(tools.restart(question.time, TimerRestart.RESTART))
                }

                // Stops the other day's timer now and starts today's, in one write.
                is TimerQuestion.OtherRunning -> {
                    started(tools.start(stopRunning = true))
                }
            }
        }
    }

    /** The open question was dismissed: nothing is written. */
    fun onDismiss() = store.closeQuestion()

    /** "Enter its end" in the question about another day's running timer: opens that day with its times. */
    fun onEnterOtherEnd() {
        val other = (store.question() as? TimerQuestion.OtherRunning)?.other ?: return
        store.closeQuestion()
        host.selectDate(other.date)
        entry.onOpen(other.date)
    }

    private fun started(result: TimerStart) {
        when (result) {
            TimerStart.STARTED -> permission.offer()
            TimerStart.ALREADY_RECORDED -> store.show(TimerMessage.CHANGED)
            TimerStart.OTHER_RUNNING -> store.show(TimerMessage.OTHER_RUNNING)
        }
    }

    private fun restarted(result: WorkoutTimeWrite) {
        when (result) {
            WorkoutTimeWrite.DONE -> permission.offer()
            WorkoutTimeWrite.CHANGED -> store.show(TimerMessage.CHANGED)
            WorkoutTimeWrite.OTHER_RUNNING -> store.show(TimerMessage.OTHER_RUNNING)
        }
    }

    private fun askAbout(question: (WorkoutTime) -> TimerQuestion) {
        val date = host.selection()
        host.launch {
            tools.times
                .observeWorkoutTime(date)
                .first()
                ?.let { store.ask(question(it)) }
        }
    }
}

/**
 * The dialog to enter or correct the start and end of a day by hand (LOG-10), for any day. The typed times and the
 * record it was opened with are in the saved state; what they resolve to is worked out by the domain
 * ([WorkoutTimeEntry]) every time the state is read, so the dialog shows the duration or the problem before Save.
 */
internal class TimerEntry(
    private val store: TimerStore,
    private val tools: HomeTimerTools,
    private val host: HomeTimerHost,
) {
    /** "Enter times" or "Correct times": opens the dialog for [date] (the selected day), with its stored times. */
    fun onOpen(date: LocalDate = host.selection()) {
        host.launch {
            val stored = tools.times.observeWorkoutTime(date).first()
            val state = store.savedState
            state[START] = stored?.start?.let(WorkoutTimeEntry::shown)?.toString()
            state[END] = stored?.end?.let(WorkoutTimeEntry::shown)?.toString()
            state[STORED] = stored?.let(WorkoutTimeCodec::encode)
            state[FAILURE] = null
            store.set(DATE, date.toString())
        }
    }

    fun onStartChange(time: LocalTime) = change(START, time)

    /** The end was picked, or cleared ([time] null: a running timer keeps running). */
    fun onEndChange(time: LocalTime?) = change(END, time)

    private fun change(
        key: String,
        time: LocalTime?,
    ) {
        if (store.savedState.get<String>(DATE) == null) return
        store.savedState[FAILURE] = null
        store.set(key, time?.toString())
    }

    /** "Save": stores the times if they are valid and the record is still what the dialog was opened with. */
    fun onSave() {
        val entry = current() ?: return
        val start = entry.start ?: return
        host.launch {
            when (tools.save(entry.date, start, entry.end, entry.stored)) {
                WorkoutTimeEntryOutcome.Saved -> onDismiss()

                // The dialog already shows why; nothing was written.
                is WorkoutTimeEntryOutcome.Invalid -> Unit

                WorkoutTimeEntryOutcome.Changed -> store.set(FAILURE, TimerMessage.CHANGED.name)

                WorkoutTimeEntryOutcome.OtherRunning -> store.set(FAILURE, TimerMessage.OTHER_RUNNING.name)
            }
        }
    }

    /** "Clear": closes the dialog and asks before the day's times are deleted. */
    fun onClear() {
        val stored = current()?.stored ?: return
        onDismiss()
        store.ask(TimerQuestion.Clear(stored))
    }

    /** Closes the dialog; nothing is written. */
    fun onDismiss() {
        val state = store.savedState
        state[START] = null
        state[END] = null
        state[STORED] = null
        state[FAILURE] = null
        store.set(DATE, null)
    }

    /** The open dialog with what the typed times resolve to now, or null when it is closed. */
    fun current(): WorkoutTimeEntryUi? {
        val state = store.savedState
        val date = state.get<String>(DATE)?.let(LocalDate::parse) ?: return null
        val stored = WorkoutTimeCodec.decode(state.get<String>(STORED))
        val start = state.get<String>(START)?.let(LocalTime::parse)
        val end = state.get<String>(END)?.let(LocalTime::parse)
        val entry =
            WorkoutTimeEntryUi(
                date = date,
                startDate = WorkoutTimeEntry.startDate(date, stored),
                start = start,
                end = end,
                stored = stored,
                endsNextDay = start != null && end != null && end < start,
                failure =
                    state.get<String>(FAILURE)?.let { name -> TimerMessage.entries.firstOrNull { it.name == name } },
            )
        val clock = tools.clock
        return when (
            val result = start?.let { WorkoutTimeEntry.resolve(date, it, end, clock.zone, clock.instant(), stored) }
        ) {
            null -> {
                entry
            }

            is WorkoutTimeEntryResult.Invalid -> {
                entry.copy(problem = result.problem)
            }

            is WorkoutTimeEntryResult.Valid -> {
                entry.copy(
                    duration =
                        result.time.end?.let {
                            WorkoutTimeRules.duration(result.time)
                        },
                )
            }
        }
    }

    private companion object {
        const val DATE = "timer_entry_date"
        const val START = "timer_entry_start"
        const val END = "timer_entry_end"
        const val STORED = "timer_entry_stored"
        const val FAILURE = "timer_entry_failure"
    }
}
