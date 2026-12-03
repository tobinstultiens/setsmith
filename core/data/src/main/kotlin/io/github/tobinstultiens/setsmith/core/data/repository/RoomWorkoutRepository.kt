package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutCommentDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutSetDao
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRangeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

internal class RoomWorkoutRepository
    @Inject
    constructor(
        private val setDao: WorkoutSetDao,
        private val commentDao: WorkoutCommentDao,
        @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : WorkoutRepository,
        WorkoutRangeRepository {
        override fun observeSetsOn(date: LocalDate): Flow<List<WorkoutSet>> =
            setDao
                .observeByDate(date)
                .map { entities -> entities.map { it.toDomain() } }
                .flowOn(ioDispatcher)

        override fun observeSetsOn(
            date: LocalDate,
            exerciseId: Long,
        ): Flow<List<WorkoutSet>> =
            setDao
                .observeByDateAndExercise(date, exerciseId)
                .map { entities -> entities.map { it.toDomain() } }
                .flowOn(ioDispatcher)

        override fun observeSetsBetween(
            from: LocalDate,
            to: LocalDate,
        ): Flow<List<WorkoutSet>> =
            setDao
                .observeBetween(from, to)
                .map { entities -> entities.map { it.toDomain() } }
                .flowOn(ioDispatcher)

        override suspend fun getWorkoutDates(): Set<LocalDate> =
            withContext(ioDispatcher) {
                setDao.getDates().toSet()
            }

        override suspend fun getSet(id: Long): WorkoutSet? =
            withContext(ioDispatcher) {
                setDao.getById(id)?.toDomain()
            }

        override suspend fun addSet(set: WorkoutSet): WorkoutSet =
            withContext(ioDispatcher) {
                setDao.insertAtEnd(set.toEntity()).toDomain()
            }

        override suspend fun getFirstSetOfPreviousWorkout(
            exerciseId: Long,
            date: LocalDate,
        ): WorkoutSet? =
            withContext(ioDispatcher) {
                setDao.getFirstOfPreviousWorkout(exerciseId, date)?.toDomain()
            }

        override suspend fun getLatestSet(exerciseId: Long): WorkoutSet? =
            withContext(ioDispatcher) {
                setDao.getLatest(exerciseId)?.toDomain()
            }

        override suspend fun updateSet(set: WorkoutSet) =
            withContext(ioDispatcher) {
                setDao.update(set.toEntity())
            }

        override suspend fun updateSetComment(
            id: Long,
            comment: String?,
        ) = withContext(ioDispatcher) {
            setDao.updateComment(id, comment.orEmpty())
        }

        override suspend fun updateSetCompleted(
            id: Long,
            isCompleted: Boolean,
        ) = withContext(ioDispatcher) {
            setDao.updateCompleted(id, isCompleted)
        }

        override suspend fun deleteSet(id: Long) =
            withContext(ioDispatcher) {
                setDao.deleteById(id)
            }

        override fun observeWorkoutComment(date: LocalDate): Flow<WorkoutComment?> =
            commentDao
                .observe(date)
                .map { it?.toDomain() }
                .flowOn(ioDispatcher)

        override suspend fun getWorkoutComments(
            from: LocalDate,
            to: LocalDate,
        ): List<WorkoutComment> =
            withContext(ioDispatcher) {
                commentDao.getBetween(from, to).map { it.toDomain() }
            }

        override suspend fun saveWorkoutComment(comment: WorkoutComment) =
            withContext(ioDispatcher) {
                commentDao.upsert(comment.toEntity())
            }

        override suspend fun deleteWorkoutComment(date: LocalDate) =
            withContext(ioDispatcher) {
                commentDao.delete(date)
            }
    }
