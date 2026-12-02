package io.github.tobinstultiens.setsmith.core.data.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.dao.MeasurementDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.MeasurementEntryDao
import io.github.tobinstultiens.setsmith.core.data.repository.RoomMeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.MeasurementRepository

/** The body tracker's DAOs and its Room repository. The database itself comes from [DatabaseModule]. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class MeasurementModule {
    @Binds
    abstract fun bindMeasurementRepository(repository: RoomMeasurementRepository): MeasurementRepository

    companion object {
        @Provides
        fun provideMeasurementDao(database: SetsmithDatabase): MeasurementDao = database.measurementDao()

        @Provides
        fun provideMeasurementEntryDao(database: SetsmithDatabase): MeasurementEntryDao = database.measurementEntryDao()
    }
}
