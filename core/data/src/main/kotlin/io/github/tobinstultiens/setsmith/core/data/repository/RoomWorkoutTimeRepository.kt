package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutTimeDao
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutTimeEntity
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.TimerStart
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTimeWrite
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTimeRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import javax.inject.Inject

/** The workout time of each day (LOG-10) on Room: each write is one transaction of [WorkoutTimeDao]. */
internal class RoomWorkoutTimeRepository
    @Inject
    constructor(
        private val dao: WorkoutTimeDao,
        @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : WorkoutTimeRepository {
        override fun observeWorkoutTime(date: LocalDate): Flow<WorkoutTime?> =
            dao
                .observe(date)
                .map { it?.toDomain() }
                .distinctUntilChanged()
                .flowOn(ioDispatcher)

        override fun observeRunningWorkoutTimes(): Flow<List<WorkoutTime>> =
            dao
                .observeRunning()
                .map { rows -> rows.map { it.toDomain() } }
                .distinctUntilChanged()
                .flowOn(ioDispatcher)

        override suspend fun getWorkoutTimesBetween(
            from: LocalDate,
            to: LocalDate,
        ): List<WorkoutTime> =
            withContext(ioDispatcher) {
                // Dates are compared as ISO text, which orders only four-digit years; LocalDate.MIN and MAX do not.
                dao.getBetween(from.coerceAtLeast(FIRST_DATE), to.coerceAtMost(LAST_DATE)).map { it.toDomain() }
            }

        override suspend fun startWorkoutTime(
            date: LocalDate,
            start: TimePoint,
            stopRunning: Boolean,
        ): TimerStart = withContext(ioDispatcher) { dao.start(WorkoutTime(date, start).toEntity(), stopRunning) }

        override suspend fun stopWorkoutTime(
            date: LocalDate,
            end: TimePoint,
        ): Boolean =
            withContext(ioDispatcher) {
                dao.stop(date, end.instant.toEpochMilli(), end.offset.totalSeconds) ==
                    1
            }

        override suspend fun saveWorkoutTime(
            time: WorkoutTime,
            seen: WorkoutTime?,
        ): WorkoutTimeWrite = withContext(ioDispatcher) { dao.saveIfSeen(time.toEntity(), seen?.toEntity()) }

        override suspend fun deleteWorkoutTime(
            date: LocalDate,
            seen: WorkoutTime,
        ): Boolean = withContext(ioDispatcher) { dao.deleteIfSeen(date, seen.toEntity()) }
    }

private val FIRST_DATE = LocalDate.of(0, 1, 1)
private val LAST_DATE = LocalDate.of(9999, 12, 31)

internal fun WorkoutTimeEntity.toDomain(): WorkoutTime =
    WorkoutTime(
        date = date,
        start = point(startUtcMillis, startOffsetSeconds),
        end = endUtcMillis?.let { point(it, endOffsetSeconds ?: 0) },
    )

internal fun WorkoutTime.toEntity(): WorkoutTimeEntity =
    WorkoutTimeEntity(
        date = date,
        startUtcMillis = start.instant.toEpochMilli(),
        startOffsetSeconds = start.offset.totalSeconds,
        endUtcMillis = end?.instant?.toEpochMilli(),
        endOffsetSeconds = end?.offset?.totalSeconds,
    )

private fun point(
    millis: Long,
    offsetSeconds: Int,
) = TimePoint(Instant.ofEpochMilli(millis), ZoneOffset.ofTotalSeconds(offsetSeconds))
