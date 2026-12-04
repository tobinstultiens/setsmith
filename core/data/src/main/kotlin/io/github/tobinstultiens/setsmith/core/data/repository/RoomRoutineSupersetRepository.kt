package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.dao.RoutineDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.toRoutineSupersets
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSuperset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineSupersetRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** The supersets of routine days (RTN-03), on the statements [RoutineDao] inherits from `RoutineSupersetDao`. */
internal class RoomRoutineSupersetRepository
    @Inject
    constructor(
        private val dao: RoutineDao,
        @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : RoutineSupersetRepository {
        override fun observeDaySupersets(dayId: Long): Flow<List<RoutineSuperset>> =
            dao
                .observeRoutineSupersetRows(dayId)
                .map { it.toRoutineSupersets() }
                .distinctUntilChanged()
                .flowOn(ioDispatcher)

        override suspend fun createRoutineSuperset(
            dayId: Long,
            routineExerciseIds: List<Long>,
            settings: SupersetSettings,
        ): SupersetWriteResult =
            withContext(ioDispatcher) { dao.createRoutineSupersetIn(dayId, routineExerciseIds, settings) }

        override suspend fun addToRoutineSuperset(
            supersetId: Long,
            routineExerciseIds: List<Long>,
        ): SupersetWriteResult =
            withContext(ioDispatcher) { dao.addToRoutineSupersetIn(supersetId, routineExerciseIds) }

        override suspend fun updateRoutineSuperset(
            supersetId: Long,
            settings: SupersetSettings,
        ): SupersetWriteResult = withContext(ioDispatcher) { dao.updateRoutineSupersetIn(supersetId, settings) }

        override suspend fun removeFromRoutineSuperset(
            supersetId: Long,
            routineExerciseId: Long,
        ): SupersetWriteResult =
            withContext(ioDispatcher) { dao.removeFromRoutineSupersetIn(supersetId, routineExerciseId) }

        override suspend fun dissolveRoutineSuperset(supersetId: Long): SupersetWriteResult =
            withContext(ioDispatcher) { dao.dissolveRoutineSupersetIn(supersetId) }
    }
