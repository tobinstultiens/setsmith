package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.TimerStart
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTimeWrite
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/**
 * In-memory [WorkoutTimeRepository] for tests, with the contracts of the real one: at most one record per day, a
 * start refused while the day has a record or another day's timer runs, compare-and-set writes. The records live in
 * [workouts] ([FakeWorkoutRepository.workoutTimes]), so the fake move and history delete see them.
 */
class FakeWorkoutTimeRepository(
    val workouts: FakeWorkoutRepository = FakeWorkoutRepository(),
) : WorkoutTimeRepository {
    private val records get() = workouts.workoutTimes

    /** Every stored record, by date. */
    val all: List<WorkoutTime> get() = records.value.values.sortedBy { it.date }

    /** Stores [time] as it is, replacing the record of its date: a test's starting point. */
    fun put(time: WorkoutTime) {
        records.update { it + (time.date to time) }
    }

    override fun observeWorkoutTime(date: LocalDate): Flow<WorkoutTime?> =
        records.map { it[date] }.distinctUntilChanged()

    override fun observeRunningWorkoutTimes(): Flow<List<WorkoutTime>> =
        records
            .map { byDate -> byDate.values.filter { it.isRunning }.sortedByDescending { it.start.instant } }
            .distinctUntilChanged()

    override suspend fun getWorkoutTimesBetween(
        from: LocalDate,
        to: LocalDate,
    ): List<WorkoutTime> = all.filter { it.date in from..to }

    override suspend fun startWorkoutTime(
        date: LocalDate,
        start: TimePoint,
        stopRunning: Boolean,
    ): TimerStart {
        val stored = records.value
        val others = stored.values.filter { it.isRunning && it.date != date }
        return when {
            date in stored -> {
                TimerStart.ALREADY_RECORDED
            }

            others.isNotEmpty() && !stopRunning -> {
                TimerStart.OTHER_RUNNING
            }

            else -> {
                records.update { byDate ->
                    byDate.mapValues { (_, time) -> if (time.isRunning) time.copy(end = start) else time } +
                        (date to WorkoutTime(date, start))
                }
                TimerStart.STARTED
            }
        }
    }

    override suspend fun stopWorkoutTime(
        date: LocalDate,
        end: TimePoint,
    ): Boolean {
        val running = records.value[date]?.takeIf { it.isRunning } ?: return false
        records.update { it + (date to running.copy(end = end)) }
        return true
    }

    override suspend fun saveWorkoutTime(
        time: WorkoutTime,
        seen: WorkoutTime?,
    ): WorkoutTimeWrite {
        val stored = records.value
        return when {
            stored[time.date] != seen -> {
                WorkoutTimeWrite.CHANGED
            }

            time.isRunning && stored.values.any { it.isRunning && it.date != time.date } -> {
                WorkoutTimeWrite.OTHER_RUNNING
            }

            else -> {
                records.update { it + (time.date to time) }
                WorkoutTimeWrite.DONE
            }
        }
    }

    override suspend fun deleteWorkoutTime(
        date: LocalDate,
        seen: WorkoutTime,
    ): Boolean {
        if (records.value[date] != seen) return false
        records.update { it - date }
        return true
    }
}
