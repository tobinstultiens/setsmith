package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.MeasurementStorageCodes
import io.github.tobinstultiens.setsmith.core.data.db.dao.MeasurementDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.MeasurementEntryDao
import io.github.tobinstultiens.setsmith.core.data.db.entity.MeasurementEntity
import io.github.tobinstultiens.setsmith.core.domain.calc.MeasurementGoalRules
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.model.Measurement
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.model.TrackedMeasurement
import io.github.tobinstultiens.setsmith.core.domain.repository.MeasurementRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal class RoomMeasurementRepository
    @Inject
    constructor(
        private val measurementDao: MeasurementDao,
        private val entryDao: MeasurementEntryDao,
        @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : MeasurementRepository {
        override fun observeMeasurements(): Flow<List<Measurement>> =
            measurementDao
                .observeAll()
                .map { entities -> entities.map { it.toDomain() } }
                .flowOn(ioDispatcher)

        override fun observeTrackedMeasurements(): Flow<List<TrackedMeasurement>> =
            measurementDao
                .observeEnabledWithLatest()
                .map { rows -> rows.map { it.toDomain() } }
                .flowOn(ioDispatcher)

        override suspend fun addMeasurement(
            name: String,
            unit: MeasurementUnit,
            customUnit: String,
        ): Measurement =
            withContext(ioDispatcher) {
                measurementDao
                    .insertAtEnd(
                        MeasurementEntity(
                            name = name,
                            unit = MeasurementStorageCodes.of(unit),
                            customUnit = if (unit == MeasurementUnit.CUSTOM) customUnit else "",
                            builtIn = null,
                            isEnabled = true,
                            position = 0,
                        ),
                    ).toDomain()
            }

        override suspend fun setMeasurementEnabled(
            id: Long,
            enabled: Boolean,
        ) = withContext(ioDispatcher) {
            measurementDao.setEnabled(id, enabled)
        }

        override suspend fun reorderMeasurements(ids: List<Long>) =
            withContext(ioDispatcher) {
                measurementDao.reorder(ids)
            }

        override suspend fun resetMeasurement(id: Long) =
            withContext(ioDispatcher) {
                entryDao.deleteAllOf(id)
            }

        override suspend fun setGoal(
            id: Long,
            goal: MeasurementGoal,
        ): Boolean =
            withContext(ioDispatcher) {
                MeasurementGoalRules.isValid(goal) &&
                    measurementDao.setGoal(
                        id = id,
                        kind = MeasurementStorageCodes.of(goal.kind),
                        value = (goal as? MeasurementGoal.SpecificValue)?.value,
                    ) > 0
            }

        override fun observeEntries(measurementId: Long): Flow<List<MeasurementEntry>> =
            entryDao
                .observeByMeasurement(measurementId)
                .map { entities -> entities.map { it.toDomain() } }
                .flowOn(ioDispatcher)

        override suspend fun getEntry(id: Long): MeasurementEntry? =
            withContext(ioDispatcher) {
                entryDao.getById(id)?.toDomain()
            }

        override suspend fun saveEntry(entry: MeasurementEntry): Long =
            withContext(ioDispatcher) {
                if (entry.id == 0L) {
                    entryDao.insert(entry.toEntity())
                } else {
                    entryDao.update(entry.toEntity())
                    entry.id
                }
            }

        override suspend fun deleteEntry(id: Long) =
            withContext(ioDispatcher) {
                entryDao.deleteById(id)
            }
    }
