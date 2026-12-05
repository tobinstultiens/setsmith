package io.github.tobinstultiens.setsmith.core.data.update

import android.content.pm.PackageInstaller
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import io.github.tobinstultiens.setsmith.core.domain.update.InstallOutcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Instant

class UpdateSystemTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `the switch is on and nothing was checked until stored`() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val preferences =
                DataStoreUpdatePreferences(
                    PreferenceDataStoreFactory.create(scope = scope) { folder.root.resolve("settings.preferences_pb") },
                )
            assertEquals(true, preferences.autoCheck.first())
            assertNull(preferences.lastCheck.first())
            preferences.setAutoCheck(false)
            preferences.setLastCheck(Instant.ofEpochMilli(1_796_466_633_000))
            assertFalse(preferences.autoCheck.first())
            assertEquals(Instant.ofEpochMilli(1_796_466_633_000), preferences.lastCheck.first())
            scope.cancel()
        }

    @Test
    fun `every install status has its outcome`() {
        val expected =
            mapOf(
                PackageInstaller.STATUS_SUCCESS to InstallOutcome.SUCCESS,
                PackageInstaller.STATUS_FAILURE_ABORTED to InstallOutcome.CANCELLED,
                PackageInstaller.STATUS_FAILURE_BLOCKED to InstallOutcome.BLOCKED,
                PackageInstaller.STATUS_FAILURE_CONFLICT to InstallOutcome.CONFLICT,
                PackageInstaller.STATUS_FAILURE_INCOMPATIBLE to InstallOutcome.INCOMPATIBLE,
                PackageInstaller.STATUS_FAILURE_INVALID to InstallOutcome.INVALID,
                PackageInstaller.STATUS_FAILURE_STORAGE to InstallOutcome.STORAGE,
                PackageInstaller.STATUS_FAILURE to InstallOutcome.FAILED,
                // STATUS_FAILURE_TIMEOUT (Android 14) and a status a newer Android may add.
                8 to InstallOutcome.FAILED,
                99 to InstallOutcome.FAILED,
            )
        expected.forEach { (status, outcome) -> assertEquals("status $status", outcome, installOutcomeOf(status)) }
    }
}
