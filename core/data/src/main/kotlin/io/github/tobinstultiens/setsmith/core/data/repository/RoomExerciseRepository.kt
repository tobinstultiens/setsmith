package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.dao.ExerciseContentsRow
import io.github.tobinstultiens.setsmith.core.data.db.dao.ExerciseDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.ExerciseWrite
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseLink
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseContents
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseUsage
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
                dao.doneSetsOf(exerciseId).map { it.toDomain() }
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
                dao.contentsOf(id)?.toDomain()
            }

        override suspend fun deleteExercise(
            id: Long,
            confirmed: ExerciseContents,
        ): ExerciseDeletion =
            withContext(ioDispatcher) {
                val row = ExerciseContentsRow(confirmed.setCount, confirmed.routineCount, confirmed.goalCount)
                when (val current = dao.deleteIfContentsAre(id, row)?.toDomain()) {
                    null -> ExerciseDeletion.NotFound
                    confirmed -> ExerciseDeletion.Deleted(current)
                    else -> ExerciseDeletion.Changed(current)
                }
            }

        override suspend fun setFavourite(
            id: Long,
            isFavourite: Boolean,
        ) = withContext(ioDispatcher) {
            dao.setFavourite(id, isFavourite)
        }

        override suspend fun updateNotes(
            id: Long,
            notes: String,
            link: String,
        ): Boolean {
            require(ExerciseLink.isValid(link)) { "not an http or https address" }
            return withContext(ioDispatcher) {
                dao.updateNotes(id, notes.trim(), ExerciseLink.normalize(link)) > 0
            }
        }

        override suspend fun setBarWeight(
            id: Long,
            barWeightKg: Double?,
        ): Boolean {
            require(barWeightKg == null || (barWeightKg.isFinite() && barWeightKg > 0.0)) { "not a bar weight" }
            return withContext(ioDispatcher) { dao.setBarWeight(id, barWeightKg) > 0 }
        }

        override fun observeExerciseUsage(): Flow<Map<Long, ExerciseUsage>> =
            dao
                .observeUsage()
                .map { rows -> rows.associate { it.exerciseId to ExerciseUsage(it.workoutCount, it.lastDate) } }
                .flowOn(ioDispatcher)

        private fun ExerciseContentsRow.toDomain() = ExerciseContents(setCount, routineCount, goalCount)
    }
