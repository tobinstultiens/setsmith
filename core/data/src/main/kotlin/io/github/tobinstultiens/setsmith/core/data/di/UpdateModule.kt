package io.github.tobinstultiens.setsmith.core.data.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.data.update.BuildEndpoint
import io.github.tobinstultiens.setsmith.core.data.update.FileUpdateDownloads
import io.github.tobinstultiens.setsmith.core.data.update.GitHubReleaseSource
import io.github.tobinstultiens.setsmith.core.data.update.HttpFetcher
import io.github.tobinstultiens.setsmith.core.data.update.PackageUpdateEnvironment
import io.github.tobinstultiens.setsmith.core.data.update.UpdateEndpoint
import io.github.tobinstultiens.setsmith.core.data.update.UpdateFiles
import io.github.tobinstultiens.setsmith.core.data.update.UrlPolicy
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.update.Fetched
import io.github.tobinstultiens.setsmith.core.domain.update.ReleaseSource
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateDownloads
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateEnvironment
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateFailure
import kotlinx.coroutines.CoroutineDispatcher
import java.io.File
import javax.inject.Singleton

/** The endpoint of this build, or none (a debug build without a test endpoint). */
internal class UpdateEndpointConfig(
    val endpoint: UpdateEndpoint?,
)

/**
 * The in-app update (UPD-01), the app's only network code: the release source and the downloads. Everything is in
 * `core/data/.../update/`; nothing else in the app opens a network connection. The device side is in
 * [UpdateDeviceModule].
 */
@Module
@InstallIn(SingletonComponent::class)
internal object UpdateModule {
    @Provides
    @Singleton
    fun provideEndpoint(
        @ApplicationContext context: Context,
    ): UpdateEndpointConfig = UpdateEndpointConfig(BuildEndpoint.resolve(context))

    @Provides
    @Singleton
    fun provideEnvironment(
        @ApplicationContext context: Context,
        config: UpdateEndpointConfig,
    ): UpdateEnvironment = PackageUpdateEnvironment(context, config.endpoint)

    @Provides
    @Singleton
    fun provideFetcher(
        config: UpdateEndpointConfig,
        environment: UpdateEnvironment,
    ): HttpFetcher =
        HttpFetcher(
            policy = config.endpoint?.policy ?: UrlPolicy(emptySet()),
            userAgent = "Setsmith/${environment.installedVersionName}",
        )

    @Provides
    @Singleton
    fun provideFiles(
        @ApplicationContext context: Context,
    ): UpdateFiles = UpdateFiles(File(context.cacheDir, "updates"))

    @Provides
    @Singleton
    fun provideReleaseSource(
        config: UpdateEndpointConfig,
        fetcher: HttpFetcher,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ): ReleaseSource =
        config.endpoint?.let { GitHubReleaseSource(it, fetcher, ioDispatcher) }
            ?: ReleaseSource { Fetched.Failure(UpdateFailure.UNEXPECTED_ANSWER) }

    @Provides
    @Singleton
    fun provideDownloads(
        files: UpdateFiles,
        fetcher: HttpFetcher,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ): UpdateDownloads = FileUpdateDownloads(files, fetcher, ioDispatcher)
}
