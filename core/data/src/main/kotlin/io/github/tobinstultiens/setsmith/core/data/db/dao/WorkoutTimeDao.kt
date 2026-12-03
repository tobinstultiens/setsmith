package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutTimeEntity
import io.github.tobinstultiens.setsmith.core.domain.model.TimerStart
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTimeWrite
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * The workout time of each day (LOG-10). Every write is one write transaction that reads what it depends on first,
 * so two writers (a tap and an automatic start, the notification's "Stop" and the dialog) never leave two running
 * timers or overwrite a record they did not see. Only this table is written here.
 */
@Dao
internal abstract class WorkoutTimeDao {
    @Query("SELECT * FROM workout_time WHERE date = :date")
    abstract fun observe(date: LocalDate): Flow<WorkoutTimeEntity?>

    @Query("SELECT * FROM workout_time WHERE date = :date")
    abstract suspend fun get(date: LocalDate): WorkoutTimeEntity?

    /** The running timers, latest start first. */
    @Query("SELECT * FROM workout_time WHERE end_utc_ms IS NULL ORDER BY start_utc_ms DESC, date DESC")
    abstract fun observeRunning(): Flow<List<WorkoutTimeEntity>>

    @Query("SELECT * FROM workout_time WHERE end_utc_ms IS NULL")
    abstract suspend fun getRunning(): List<WorkoutTimeEntity>

    /** The records from [from] to [to], both included; dates are ISO text, which sorts by date. */
    @Query("SELECT * FROM workout_time WHERE date BETWEEN :from AND :to ORDER BY date")
    abstract suspend fun getBetween(
        from: LocalDate,
        to: LocalDate,
    ): List<WorkoutTimeEntity>

    @Insert
    abstract suspend fun insert(time: WorkoutTimeEntity)

    @Upsert
    abstract suspend fun upsert(time: WorkoutTimeEntity)

    /** Writes the end of the running timer of [date]; returns how many rows changed (0 or 1). */
    @Query(
        "UPDATE workout_time SET end_utc_ms = :endMillis, end_offset_s = :endOffsetSeconds " +
            "WHERE date = :date AND end_utc_ms IS NULL",
    )
    abstract suspend fun stop(
        date: LocalDate,
        endMillis: Long,
        endOffsetSeconds: Int,
    ): Int

    @Query("DELETE FROM workout_time WHERE date = :date")
    abstract suspend fun delete(date: LocalDate): Int

    /**
     * Starts [time] (a record without an end) if its day has none. Another day's running timer refuses it, unless
     * [stopRunning]: then each one is stopped at [time]'s start first.
     */
    @Transaction
    open suspend fun start(
        time: WorkoutTimeEntity,
        stopRunning: Boolean,
    ): TimerStart {
        val others = getRunning()
        return when {
            get(time.date) != null -> {
                TimerStart.ALREADY_RECORDED
            }

            others.isNotEmpty() && !stopRunning -> {
                TimerStart.OTHER_RUNNING
            }

            else -> {
                others.forEach { check(stop(it.date, time.startUtcMillis, time.startOffsetSeconds) == 1) }
                insert(time)
                TimerStart.STARTED
            }
        }
    }

    /**
     * Stores [time] if the record of its day is still [seen] (null: none); a running [time] is refused while another
     * day's timer runs.
     */
    @Transaction
    open suspend fun saveIfSeen(
        time: WorkoutTimeEntity,
        seen: WorkoutTimeEntity?,
    ): WorkoutTimeWrite =
        when {
            get(time.date) != seen -> {
                WorkoutTimeWrite.CHANGED
            }

            time.endUtcMillis == null && getRunning().any { it.date != time.date } -> {
                WorkoutTimeWrite.OTHER_RUNNING
            }

            else -> {
                upsert(time)
                WorkoutTimeWrite.DONE
            }
        }

    /** Deletes the record of [date] if it is still [seen]. */
    @Transaction
    open suspend fun deleteIfSeen(
        date: LocalDate,
        seen: WorkoutTimeEntity,
    ): Boolean {
        if (get(date) != seen) return false
        return delete(date) == 1
    }
}
