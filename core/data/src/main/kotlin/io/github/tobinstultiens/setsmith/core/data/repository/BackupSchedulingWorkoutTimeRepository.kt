package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.TimerStart
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTimeWrite
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTimeRepository
import java.time.LocalDate

/**
 * The [WorkoutTimeRepository] the app gets: [times], plus a reschedule of the automatic backup (DAT-02) after every
 * write that changed something, like after any other change to the workout log (see
 * [BackupSchedulingWorkoutRepository]). A refused write changed nothing and schedules nothing, and neither does one
 * that throws.
 *
 * Reads (`get...`, `observe...`) pass through unchanged; a test fails if a new write is not overridden here.
 * Scheduling never makes a change fail: the change is stored first, and a scheduling error is only logged.
 */
internal class BackupSchedulingWorkoutTimeRepository(
    private val times: WorkoutTimeRepository,
    private val scheduler: AutomaticBackupScheduler,
) : WorkoutTimeRepository by times {
    override suspend fun startWorkoutTime(
        date: LocalDate,
        start: TimePoint,
        stopRunning: Boolean,
    ): TimerStart =
        times.startWorkoutTime(date, start, stopRunning).also {
            if (it == TimerStart.STARTED) scheduler.scheduleAfterChangeQuietly()
        }

    override suspend fun stopWorkoutTime(
        date: LocalDate,
        end: TimePoint,
    ): Boolean = times.stopWorkoutTime(date, end).scheduledIf { it }

    override suspend fun saveWorkoutTime(
        time: WorkoutTime,
        seen: WorkoutTime?,
    ): WorkoutTimeWrite = times.saveWorkoutTime(time, seen).scheduledIf { it == WorkoutTimeWrite.DONE }

    override suspend fun deleteWorkoutTime(
        date: LocalDate,
        seen: WorkoutTime,
    ): Boolean = times.deleteWorkoutTime(date, seen).scheduledIf { it }

    private suspend fun <T> T.scheduledIf(changed: (T) -> Boolean): T =
        also { if (changed(it)) scheduler.scheduleAfterChangeQuietly() }
}
