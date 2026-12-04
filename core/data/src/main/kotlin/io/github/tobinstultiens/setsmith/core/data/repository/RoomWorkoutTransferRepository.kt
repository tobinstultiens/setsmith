package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutTransferDao
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogRequest
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMovePlan
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMoveResult
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTransferRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

/**
 * Copying and moving a day's workout (LOG-08) on Room: each write is one transaction of [WorkoutTransferDao]. The
 * record marks are rebuilt in that transaction with the rule the caller passes, the one the stamp describes, so the
 * stamp (`application_id`) stays valid and is not touched.
 */
internal class RoomWorkoutTransferRepository
    @Inject
    constructor(
        private val dao: WorkoutTransferDao,
        @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : WorkoutTransferRepository {
        override fun observeWorkoutDates(): Flow<Set<LocalDate>> =
            dao
                .observeDates()
                .map { it.toSet() }
                .distinctUntilChanged()
                .flowOn(ioDispatcher)

        override suspend fun copySets(
            request: WorkoutCopyRequest,
            rule: RecordRule,
        ): WorkoutCopyResult =
            withContext(ioDispatcher) {
                dao.copySets(request.source, request.target, request.seen, request.seenSupersets, request.picks, rule)
            }

        override suspend fun copyPreviousWorkout(
            target: LocalDate,
            rule: RecordRule,
        ): WorkoutCopyResult = withContext(ioDispatcher) { dao.copyPreviousWorkout(target, rule) }

        override suspend fun logRoutineDay(
            request: RoutineLogRequest,
            rule: RecordRule,
        ): RoutineLogResult = withContext(ioDispatcher) { dao.logRoutineDay(request, rule) }

        override suspend fun moveWorkout(
            confirmed: WorkoutMovePlan,
            rule: RecordRule,
        ): WorkoutMoveResult = withContext(ioDispatcher) { dao.moveWorkout(confirmed, rule) }
    }
