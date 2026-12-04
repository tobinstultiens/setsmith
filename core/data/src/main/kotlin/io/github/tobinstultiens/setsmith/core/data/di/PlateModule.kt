package io.github.tobinstultiens.setsmith.core.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.dao.PlateDao
import io.github.tobinstultiens.setsmith.core.data.repository.BackupSchedulingPlateRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomPlateRepository
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.repository.PlateRepository

/** The plates of the plate calculator (TLS-03). */
@Module
@InstallIn(SingletonComponent::class)
internal object PlateModule {
    /** Plates are the user's data, so every change to them reschedules the automatic backup (DAT-02). */
    @Provides
    fun providePlateRepository(
        repository: RoomPlateRepository,
        scheduler: AutomaticBackupScheduler,
    ): PlateRepository = BackupSchedulingPlateRepository(repository, scheduler)

    @Provides
    fun providePlateDao(database: SetsmithDatabase): PlateDao = database.plateDao
}
