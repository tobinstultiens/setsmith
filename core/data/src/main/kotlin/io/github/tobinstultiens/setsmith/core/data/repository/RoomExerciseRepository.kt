package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.dao.ExerciseDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.ExerciseWrite
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseContents
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdate
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdateResult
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
                dao.insertIfNameFree(exercise.toEntity())
            }

        override suspend fun getLoggedSets(exerciseId: Long): List<WorkoutSet> =
            withContext(ioDispatcher) {
                dao.setsOf(exerciseId).map { it.toDomain() }
            }

        override suspend fun updateExercise(update: ExerciseUpdate): ExerciseUpdateResult =
            withContext(ioDispatcher) {
                val written =
                    dao.updateWithHistory(
                        exercise = update.exercise.toEntity(),
                        basedOn = update.basedOn.toEntity(),
                        typeChange = update.typeChange,
                        keepNumbers = update.keepNumbers,
                    )
                when (written) {
                    ExerciseWrite.UPDATED -> ExerciseUpdateResult.Updated
                    ExerciseWrite.CHANGED -> ExerciseUpdateResult.Changed
                    ExerciseWrite.NOT_FOUND -> ExerciseUpdateResult.NotFound
                }
            }

        override suspend fun getExerciseContents(id: Long): ExerciseContents? =
            withContext(ioDispatcher) {
                dao.setCountOf(id)?.let(::ExerciseContents)
            }

        override suspend fun deleteExercise(
            id: Long,
            confirmed: ExerciseContents,
        ): ExerciseDeletion =
            withContext(ioDispatcher) {
                val current = dao.deleteIfSetCountIs(id, confirmed.setCount)?.let(::ExerciseContents)
                when (current) {
                    null -> ExerciseDeletion.NotFound
                    confirmed -> ExerciseDeletion.Deleted(current)
                    else -> ExerciseDeletion.Changed(current)
                }
            }
    }
