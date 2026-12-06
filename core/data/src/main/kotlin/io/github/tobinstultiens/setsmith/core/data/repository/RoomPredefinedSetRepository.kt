package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.dao.PredefinedSetPlanDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.toDomain
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PlanWriteResult
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.repository.PredefinedSetRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** The predefined sets of the routine exercises (RTN-02) and their plans (EFF-01), on [PredefinedSetPlanDao]. */
internal class RoomPredefinedSetRepository
    @Inject
    constructor(
        private val dao: PredefinedSetPlanDao,
        @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : PredefinedSetRepository {
        override fun observePredefinedSets(routineExerciseId: Long): Flow<List<PredefinedSet>> =
            dao
                .observePredefinedSetsOf(routineExerciseId)
                .map { rows -> rows.map { it.toDomain() } }
                .flowOn(ioDispatcher)

        override fun observeDayPredefinedSets(dayId: Long): Flow<List<PredefinedSet>> =
            dao
                .observePredefinedSetsOfDay(dayId)
                .map { rows -> rows.map { it.toDomain() } }
                .flowOn(ioDispatcher)

        override suspend fun addPredefinedSet(
            routineExerciseId: Long,
            values: PredefinedSetValues,
        ): Long? =
            withContext(ioDispatcher) {
                dao.insertPredefinedSetAtEnd(routineExerciseId, values)
            }

        override suspend fun updatePredefinedSet(
            id: Long,
            values: PredefinedSetValues,
        ): Boolean =
            withContext(ioDispatcher) {
                dao.updatePredefinedSetAndPlan(id, values) > 0
            }

        override suspend fun updatePredefinedSetPlan(
            id: Long,
            plan: PredefinedSetPlan,
            type: ExerciseType,
        ): PlanWriteResult =
            withContext(ioDispatcher) {
                dao.updatePredefinedSetPlan(id, plan, type)
            }

        override suspend fun addPredefinedSetWithPlan(
            routineExerciseId: Long,
            values: PredefinedSetValues,
            plan: PredefinedSetPlan,
            type: ExerciseType,
        ): Long? =
            withContext(ioDispatcher) {
                dao.insertPredefinedSetWithPlan(routineExerciseId, values, plan, type)
            }

        override suspend fun updatePredefinedSetWithPlan(
            id: Long,
            values: PredefinedSetValues,
            plan: PredefinedSetPlan,
            type: ExerciseType,
            rangeAndEffortForAll: Boolean,
        ): Boolean =
            withContext(ioDispatcher) {
                dao.updatePredefinedSetWithPlan(id, values, plan, type, rangeAndEffortForAll)
            }

        override suspend fun applyRangeAndEffortToAll(fromSetId: Long): Int? =
            withContext(ioDispatcher) {
                dao.applyRangeAndEffortToAll(fromSetId)
            }

        override suspend fun deletePredefinedSet(id: Long) =
            withContext(ioDispatcher) {
                dao.deletePredefinedSetById(id)
            }

        override suspend fun reorderPredefinedSets(
            routineExerciseId: Long,
            ids: List<Long>,
        ) = withContext(ioDispatcher) {
            dao.reorderPredefinedSets(routineExerciseId, ids)
        }
    }
