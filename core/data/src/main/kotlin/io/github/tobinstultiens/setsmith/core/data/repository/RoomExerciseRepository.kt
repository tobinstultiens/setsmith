package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.dao.ExerciseDao
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal class RoomExerciseRepository
    @Inject
    constructor(
        private val dao: ExerciseDao,
        @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : ExerciseRepository {
        override fun observeExercises(): Flow<List<Exercise>> =
            dao
                .observeAll()
                .map { entities -> entities.map { it.toDomain() } }
                .flowOn(ioDispatcher)

        override fun observeExercisesInCategory(categoryId: Long): Flow<List<Exercise>> =
            dao
                .observeByCategory(categoryId)
                .map { entities -> entities.map { it.toDomain() } }
                .flowOn(ioDispatcher)

        override suspend fun getExercise(id: Long): Exercise? =
            withContext(ioDispatcher) {
                dao.getById(id)?.toDomain()
            }

        override suspend fun addExercise(exercise: Exercise): Long =
            withContext(ioDispatcher) {
                dao.insert(exercise.toEntity().copy(id = 0))
            }

        override suspend fun updateExercise(exercise: Exercise) =
            withContext(ioDispatcher) {
                dao.update(exercise.toEntity())
            }

        override suspend fun deleteExercise(id: Long) =
            withContext(ioDispatcher) {
                dao.deleteById(id)
            }
    }
