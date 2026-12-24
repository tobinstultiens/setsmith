package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.dao.RoutineContentsRow
import io.github.tobinstultiens.setsmith.core.data.db.dao.RoutineDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.RoutineDaySummaryRow
import io.github.tobinstultiens.setsmith.core.data.db.entity.RoutineDayEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.RoutineEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.RoutineExerciseEntity
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedExercise
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedSuperset
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineContents
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDay
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDayDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDaySummary
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineExercise
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSummary
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineDayRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Routines, their days and the exercises of the days, on [RoutineDao]; one class for the three interfaces. */
internal class RoomRoutineRepository
    @Inject
    constructor(
        private val dao: RoutineDao,
        @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : RoutineRepository,
        RoutineDayRepository,
        RoutineExerciseRepository {
        override fun observeRoutines(): Flow<List<RoutineSummary>> =
            dao
                .observeSummaries()
                .map { rows -> rows.map { RoutineSummary(Routine(it.id, it.name, it.notes), it.dayCount) } }
                .flowOn(ioDispatcher)

        override fun observeRoutine(id: Long): Flow<Routine?> =
            dao
                .observeRoutine(id)
                .map { it?.toDomain() }
                .distinctUntilChanged()
                .flowOn(ioDispatcher)

        override suspend fun addRoutine(routine: Routine): Long =
            withContext(ioDispatcher) {
                dao.insertIfNameFree(RoutineEntity(name = routine.name, notes = routine.notes))
            }

        override suspend fun updateRoutine(routine: Routine): Boolean =
            withContext(ioDispatcher) {
                dao.updateIfNameFree(routine.id, routine.name, routine.notes)
            }

        override suspend fun copyRoutine(
            id: Long,
            name: String,
        ): Long? =
            withContext(ioDispatcher) {
                dao.copy(id, name)
            }

        override suspend fun getRoutineContents(id: Long): RoutineContents? =
            withContext(ioDispatcher) {
                dao.contentsOf(id)?.toDomain()
            }

        override suspend fun deleteRoutine(
            id: Long,
            confirmed: RoutineContents,
        ): RoutineDeletion =
            withContext(ioDispatcher) {
                val row = RoutineContentsRow(confirmed.dayCount, confirmed.exerciseCount)
                when (val current = dao.deleteIfContentsAre(id, row)?.toDomain()) {
                    null -> RoutineDeletion.NotFound
                    confirmed -> RoutineDeletion.Deleted(current)
                    else -> RoutineDeletion.Changed(current)
                }
            }

        override fun observeDays(routineId: Long): Flow<List<RoutineDaySummary>> =
            dao
                .observeDaySummaries(routineId)
                .map { rows -> rows.map { it.toDomain() } }
                .flowOn(ioDispatcher)

        override fun observeDay(id: Long): Flow<RoutineDay?> =
            dao
                .observeDay(id)
                .map { it?.toDomain() }
                .distinctUntilChanged()
                .flowOn(ioDispatcher)

        override suspend fun addDay(
            routineId: Long,
            name: String,
        ): Long? =
            withContext(ioDispatcher) {
                dao.insertDayAtEnd(routineId, name)
            }

        override suspend fun renameDay(
            id: Long,
            name: String,
        ): Boolean =
            withContext(ioDispatcher) {
                dao.setDayName(id, name) > 0
            }

        override suspend fun copyDay(
            id: Long,
            routineId: Long,
        ): Long? =
            withContext(ioDispatcher) {
                dao.copyDayToEnd(id, routineId)
            }

        override suspend fun reorderDays(
            routineId: Long,
            ids: List<Long>,
        ) = withContext(ioDispatcher) {
            dao.reorderDays(routineId, ids)
        }

        override suspend fun getDayExerciseCount(id: Long): Int? =
            withContext(ioDispatcher) {
                dao.exerciseCountOf(id)
            }

        override suspend fun deleteDay(
            id: Long,
            confirmedExerciseCount: Int,
        ): RoutineDayDeletion =
            withContext(ioDispatcher) {
                when (val current = dao.deleteDayIfCountIs(id, confirmedExerciseCount)) {
                    null -> RoutineDayDeletion.NotFound
                    confirmedExerciseCount -> RoutineDayDeletion.Deleted(current)
                    else -> RoutineDayDeletion.Changed(current)
                }
            }

        override fun observeDayExercises(dayId: Long): Flow<List<RoutineExercise>> =
            dao
                .observeDayExercises(dayId)
                .map { entries -> entries.map { it.toDomain() } }
                .flowOn(ioDispatcher)

        override suspend fun addExercisesToDay(
            dayId: Long,
            exerciseIds: List<Long>,
        ): Boolean =
            withContext(ioDispatcher) {
                dao.appendExercises(dayId, exerciseIds)
            }

        override suspend fun addPlannedExercisesToDay(
            dayId: Long,
            exercises: List<PlannedExercise>,
            supersets: List<PlannedSuperset>,
        ): Boolean =
            withContext(ioDispatcher) {
                dao.appendPlannedExercises(dayId, exercises, supersets)
            }

        override fun observeDayExercise(id: Long): Flow<RoutineExercise?> =
            dao
                .observeDayExercise(id)
                .map { it?.toDomain() }
                .distinctUntilChanged()
                .flowOn(ioDispatcher)

        override suspend fun reorderDayExercises(
            dayId: Long,
            ids: List<Long>,
        ) = withContext(ioDispatcher) {
            dao.reorderExercises(dayId, ids)
        }

        override suspend fun moveExerciseToDay(
            id: Long,
            targetDayId: Long,
        ): Boolean =
            withContext(ioDispatcher) {
                dao.moveExercise(id, targetDayId)
            }

        override suspend fun removeExerciseFromDay(id: Long) =
            withContext(ioDispatcher) {
                dao.deleteDayExercise(id)
            }
    }

private fun RoutineEntity.toDomain() = Routine(id = id, name = name, notes = notes)

private fun RoutineDayEntity.toDomain() = RoutineDay(id = id, routineId = routineId, name = name, position = position)

private fun RoutineDaySummaryRow.toDomain() =
    RoutineDaySummary(RoutineDay(id = id, routineId = routineId, name = name, position = position), exerciseCount)

private fun RoutineExerciseEntity.toDomain() =
    RoutineExercise(id = id, dayId = dayId, exerciseId = exerciseId, position = position)

private fun RoutineContentsRow.toDomain() = RoutineContents(dayCount = dayCount, exerciseCount = exerciseCount)
