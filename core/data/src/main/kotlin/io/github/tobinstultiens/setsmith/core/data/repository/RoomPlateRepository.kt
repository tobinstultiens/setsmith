package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.dao.PlateDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.toDomainOrNull
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.model.Plate
import io.github.tobinstultiens.setsmith.core.domain.repository.PlateRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** The plates of the plate calculator (TLS-03) on Room: each write is one transaction of [PlateDao]. */
internal class RoomPlateRepository
    @Inject
    constructor(
        private val dao: PlateDao,
        @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : PlateRepository {
        override fun observePlates(): Flow<List<Plate>> =
            dao
                .observeAll()
                .map { rows -> rows.mapNotNull { it.toDomainOrNull() } }
                .distinctUntilChanged()
                .flowOn(ioDispatcher)

        override suspend fun addPlate(plate: Plate): Long? = withContext(ioDispatcher) { dao.insertIfValid(plate) }

        override suspend fun updatePlate(plate: Plate): Boolean = withContext(ioDispatcher) { dao.updateIfValid(plate) }

        override suspend fun deletePlate(id: Long): Boolean = withContext(ioDispatcher) { dao.deleteCustom(id) }

        override suspend fun restoreDefaults(unit: UnitSystem) = withContext(ioDispatcher) { dao.restoreDefaults(unit) }
    }
