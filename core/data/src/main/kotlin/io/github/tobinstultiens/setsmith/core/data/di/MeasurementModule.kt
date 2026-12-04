package io.github.tobinstultiens.setsmith.core.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.dao.MeasurementDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.MeasurementEntryDao
import io.github.tobinstultiens.setsmith.core.data.repository.BackupSchedulingMeasurementRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomMeasurementHistoryRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomMeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.repository.MeasurementHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.MeasurementRepository

/** The body tracker's DAOs and its Room repository. The database itself comes from [DatabaseModule]. */
@Module
@InstallIn(SingletonComponent::class)
internal object MeasurementModule {
    /**
     * The body tracker's measurements, entries and goals (BDY-02) are the user's data, so every change to them
     * reschedules the automatic backup (DAT-02).
     */
    @Provides
    fun provideMeasurementRepository(
        repository: RoomMeasurementRepository,
        scheduler: AutomaticBackupScheduler,
    ): MeasurementRepository = BackupSchedulingMeasurementRepository(repository, scheduler)

    /** The combined history only reads, so it needs no backup scheduling. */
    @Provides
    fun provideMeasurementHistoryRepository(
        repository: RoomMeasurementHistoryRepository,
    ): MeasurementHistoryRepository = repository

    @Provides
    fun provideMeasurementDao(database: SetsmithDatabase): MeasurementDao = database.measurementDao()

    @Provides
    fun provideMeasurementEntryDao(database: SetsmithDatabase): MeasurementEntryDao = database.measurementEntryDao()
}
