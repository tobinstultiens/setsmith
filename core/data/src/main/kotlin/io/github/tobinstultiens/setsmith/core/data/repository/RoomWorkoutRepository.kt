package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutCommentDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutSetDao
import io.github.tobinstultiens.setsmith.core.domain.calc.DropWeightRule
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.model.EffortEdit
import io.github.tobinstultiens.setsmith.core.domain.model.SetDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.SetDoneResult
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseRemoval
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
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

        override suspend fun updateSetValues(set: WorkoutSet) =
            withContext(ioDispatcher) {
                val values = set.toEntity()
                setDao.updateValues(
                    id = values.id,
                    weightKg = values.weightKg,
                    reps = values.reps,
                    distanceMetres = values.distanceMetres,
                    distanceUnit = values.distanceUnit,
                    durationSeconds = values.durationSeconds,
                )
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

        override suspend fun deleteSet(id: Long): SetDeletion =
            withContext(ioDispatcher) {
                setDao.deleteChain(id)
            }

        override suspend fun getDatesWithSets(): Set<LocalDate> =
            withContext(ioDispatcher) {
                setDao.getDatesWithSets().toSet()
            }

        override suspend fun addDrop(
            parentId: Long,
            drop: WorkoutSet,
        ): WorkoutSet? =
            withContext(ioDispatcher) {
                setDao.insertDrop(parentId, drop.toEntity())?.toDomain()
            }

        override suspend fun addSetWithDrops(
            set: WorkoutSet,
            drops: List<WorkoutSet>,
        ): WorkoutSet =
            withContext(ioDispatcher) {
                setDao.insertWithDrops(set.toEntity(), drops.map { it.toEntity() }).toDomain()
            }

        override suspend fun updateSetValuesAndEffort(
            set: WorkoutSet,
            effort: EffortEdit,
        ) = withContext(ioDispatcher) {
            setDao.updateValuesAndEffort(set.toEntity(), effort)
        }

        override suspend fun markSetDone(
            id: Long,
            values: SetValues,
            effort: EffortEdit,
            dropWeight: DropWeightRule,
            records: RecordRule,
        ): SetDoneResult =
            withContext(ioDispatcher) {
                setDao.markDone(id, values, effort, dropWeight, records)
            }

        override suspend fun deletePlannedSets(date: LocalDate): Int =
            withContext(ioDispatcher) {
                setDao.deletePlanned(date)
            }

        override suspend fun reorderSets(
            date: LocalDate,
            exerciseId: Long,
            setIds: List<Long>,
        ) = withContext(ioDispatcher) {
            setDao.reorderSets(date, exerciseId, setIds)
        }

        override suspend fun reorderExercises(
            date: LocalDate,
            exerciseIds: List<Long>,
        ) = withContext(ioDispatcher) {
            setDao.reorderExercises(date, exerciseIds)
        }

        override suspend fun moveSetsToExercise(
            date: LocalDate,
            fromExerciseId: Long,
            toExerciseId: Long,
        ): Int =
            withContext(ioDispatcher) {
                setDao.moveSets(date, fromExerciseId, toExerciseId)
            }

        override suspend fun deleteExercisesOn(
            date: LocalDate,
            exerciseIds: List<Long>,
            confirmed: WorkoutExerciseRemoval,
        ): WorkoutExerciseDeletion =
            withContext(ioDispatcher) {
                setDao.deleteIfRemovalIs(date, exerciseIds, confirmed)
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
