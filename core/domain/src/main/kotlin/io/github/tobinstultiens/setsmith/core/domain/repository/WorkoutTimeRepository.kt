package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.TimerStart
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTimeWrite
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * The time of each day's workout (LOG-10): at most one [WorkoutTime] per date. Every write is one transaction that
 * checks what it depends on, so a tap, an automatic start or stop and the notification's "Stop" may meet without
 * leaving two running timers or overwriting what another just wrote. All functions are main-safe.
 *
 * Moving a workout and deleting workout history change these records too, inside their own transactions
 * (`WorkoutTransferRepository.moveWorkout`, `HistoryDeletionRepository.deleteIfCountsAre`).
 */
interface WorkoutTimeRepository {
    /** The record of [date], or null; emits again whenever it changes. */
    fun observeWorkoutTime(date: LocalDate): Flow<WorkoutTime?>

    /** Every running timer (normally none or one), latest start first; emits again whenever they change. */
    fun observeRunningWorkoutTimes(): Flow<List<WorkoutTime>>

    /** The records from [from] to [to], both included, by date; empty if [from] is after [to]. For the analysis (PRG-06). */
    suspend fun getWorkoutTimesBetween(
        from: LocalDate,
        to: LocalDate,
    ): List<WorkoutTime>

    /**
     * Starts the timer of [date] at [start] if the day has no record yet. Another day's running timer refuses the
     * start, unless [stopRunning]: then it is stopped at [start] in the same transaction.
     */
    suspend fun startWorkoutTime(
        date: LocalDate,
        start: TimePoint,
        stopRunning: Boolean = false,
    ): TimerStart

    /** Stops the timer of [date] at [end] if it is running; false when there was no running timer to stop. */
    suspend fun stopWorkoutTime(
        date: LocalDate,
        end: TimePoint,
    ): Boolean

    /**
     * Stores [time] as the record of its date if the stored record is still [seen] (null: none). A running [time] is
     * refused while another day's timer runs.
     */
    suspend fun saveWorkoutTime(
        time: WorkoutTime,
        seen: WorkoutTime?,
    ): WorkoutTimeWrite

    /** Deletes the record of [date] if it is still [seen]; false when nothing was deleted. */
    suspend fun deleteWorkoutTime(
        date: LocalDate,
        seen: WorkoutTime,
    ): Boolean
}
