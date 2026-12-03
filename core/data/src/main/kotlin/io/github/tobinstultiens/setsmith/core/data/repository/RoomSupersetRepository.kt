package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.dao.SupersetDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutTransferDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.toSupersets
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.repository.SupersetRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

/**
 * Supersets (LOG-11) on Room: each write is one transaction of [SupersetDao], and "Copy superset" one of
 * [WorkoutTransferDao], which copies sets by the rules of "Copy workout" and rebuilds the record marks with the rule
 * the caller passes, so the record stamp (`application_id`) stays valid.
 */
internal class RoomSupersetRepository
    @Inject
    constructor(
        private val dao: SupersetDao,
        private val transfers: WorkoutTransferDao,
        @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : SupersetRepository {
        override fun observeSupersetsOn(date: LocalDate): Flow<List<Superset>> =
            dao
                .observeRowsOn(date)
                .map { it.toSupersets() }
                .distinctUntilChanged()
                .flowOn(ioDispatcher)

        override fun observeRecentSupersets(
            before: LocalDate,
            limit: Int,
        ): Flow<List<Superset>> =
            dao
                .observeRecentRows(before, limit)
                .map { it.toSupersets(newestFirst = true) }
                .distinctUntilChanged()
                .flowOn(ioDispatcher)

        override suspend fun createSuperset(
            date: LocalDate,
            exerciseIds: List<Long>,
            settings: SupersetSettings,
        ): SupersetWriteResult = withContext(ioDispatcher) { dao.create(date, exerciseIds, settings) }

        override suspend fun addToSuperset(
            supersetId: Long,
            exerciseIds: List<Long>,
        ): SupersetWriteResult = withContext(ioDispatcher) { dao.add(supersetId, exerciseIds) }

        override suspend fun updateSuperset(
            supersetId: Long,
            settings: SupersetSettings,
        ): SupersetWriteResult = withContext(ioDispatcher) { dao.update(supersetId, settings) }

        override suspend fun removeFromSuperset(
            supersetId: Long,
            exerciseId: Long,
        ): SupersetWriteResult = withContext(ioDispatcher) { dao.remove(supersetId, exerciseId) }

        override suspend fun dissolveSuperset(supersetId: Long): SupersetWriteResult =
            withContext(ioDispatcher) { dao.dissolve(supersetId) }

        override suspend fun copySuperset(
            request: SupersetCopyRequest,
            rule: RecordRule,
        ): WorkoutCopyResult = withContext(ioDispatcher) { transfers.copySuperset(request.seen, request.target, rule) }
    }
