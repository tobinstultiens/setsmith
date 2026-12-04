package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.dao.GoalDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.toDomainOrNull
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.GoalRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** The exercise goals (PRG-07) on Room: each write is one transaction of [GoalDao]. */
internal class RoomGoalRepository
    @Inject
    constructor(
        private val dao: GoalDao,
        @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : GoalRepository {
        override fun observeGoals(): Flow<List<Goal>> =
            dao
                .observeAll()
                .map { rows -> rows.mapNotNull { it.toDomainOrNull() } }
                .distinctUntilChanged()
                .flowOn(ioDispatcher)

        override fun observeGoalSets(): Flow<List<WorkoutSet>> =
            dao
                .observeGoalSets()
                .map { rows -> rows.map { it.toDomain() } }
                .distinctUntilChanged()
                .flowOn(ioDispatcher)

        override suspend fun addGoal(goal: Goal): Long? = withContext(ioDispatcher) { dao.insertAtEnd(goal) }

        override suspend fun updateGoal(goal: Goal): Boolean = withContext(ioDispatcher) { dao.updateIfValid(goal) }

        override suspend fun deleteGoal(id: Long): Boolean = withContext(ioDispatcher) { dao.deleteById(id) > 0 }

        override suspend fun reorderGoals(ids: List<Long>) = withContext(ioDispatcher) { dao.reorder(ids) }
    }
