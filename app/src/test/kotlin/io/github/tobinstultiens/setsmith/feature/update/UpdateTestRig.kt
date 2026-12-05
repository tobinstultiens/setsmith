package io.github.tobinstultiens.setsmith.feature.update

import io.github.tobinstultiens.setsmith.core.domain.update.AppVersion
import io.github.tobinstultiens.setsmith.core.domain.update.FakeNetworkMonitor
import io.github.tobinstultiens.setsmith.core.domain.update.FakeReleaseSource
import io.github.tobinstultiens.setsmith.core.domain.update.FakeUpdateDownloads
import io.github.tobinstultiens.setsmith.core.domain.update.FakeUpdateEnvironment
import io.github.tobinstultiens.setsmith.core.domain.update.FakeUpdateInstaller
import io.github.tobinstultiens.setsmith.core.domain.update.FakeUpdatePreferences
import io.github.tobinstultiens.setsmith.core.domain.update.FakeUpdateVerifier
import io.github.tobinstultiens.setsmith.core.domain.update.Fetched
import io.github.tobinstultiens.setsmith.core.domain.update.StoredUpdate
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateFixtures
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * A real [UpdateManager] on fakes, running its steps at once (unconfined), with the ViewModel the screens use.
 * Installed: 1.0.0; the release found: 1.1.0.
 */
internal class UpdateTestRig(
    readyAtStart: Boolean = false,
) {
    val environment = FakeUpdateEnvironment(installedVersionName = "1.0.0")
    val source = FakeReleaseSource(Fetched.Success(UpdateFixtures.release("v1.1.0")))
    val downloads = FakeUpdateDownloads()
    val verifier = FakeUpdateVerifier()
    val installer = FakeUpdateInstaller()
    val preferences = FakeUpdatePreferences(lastCheck = Instant.parse("2026-12-05T09:00:00Z"))
    val network = FakeNetworkMonitor()
    val update = UpdateFixtures.update(AppVersion(1, 1, 0))

    init {
        if (readyAtStart) downloads.files[update.version] = StoredUpdate(update, "ab".repeat(32))
    }

    val manager =
        UpdateManager(
            environment,
            source,
            downloads,
            verifier,
            installer,
            preferences,
            network,
            Clock.fixed(Instant.parse("2026-12-05T10:00:00Z"), ZoneOffset.UTC),
            CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        )

    fun start(): UpdateTestRig = also { manager.onAppStart() }

    fun viewModel() = UpdateViewModel(manager, preferences, environment)
}
