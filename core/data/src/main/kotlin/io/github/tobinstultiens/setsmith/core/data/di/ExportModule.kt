package io.github.tobinstultiens.setsmith.core.data.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.data.backup.BackupLocations
import io.github.tobinstultiens.setsmith.core.data.export.ContentResolverExportDocuments
import io.github.tobinstultiens.setsmith.core.data.export.FileCsvExportRepository
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.export.CsvExportWriter
import io.github.tobinstultiens.setsmith.core.domain.repository.CsvExportRepository
import kotlinx.coroutines.CoroutineDispatcher
import java.io.File
import javax.inject.Singleton

/** CSV export (DAT-03): the file-based repository. */
@Module
@InstallIn(SingletonComponent::class)
internal object ExportModule {
    @Provides
    @Singleton
    fun provideCsvExportRepository(
        @ApplicationContext context: Context,
        writer: CsvExportWriter,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ): CsvExportRepository =
        FileCsvExportRepository(
            writer = writer,
            documents = ContentResolverExportDocuments(context),
            shareDir = File(context.cacheDir, BackupLocations.SHARE_DIR_NAME),
            ioDispatcher = ioDispatcher,
        )
}
