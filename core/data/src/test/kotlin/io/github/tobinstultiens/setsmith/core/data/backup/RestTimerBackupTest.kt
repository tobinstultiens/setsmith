package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.context
import io.github.tobinstultiens.setsmith.core.data.resttimer.DataStoreRestTimerStateRepository
import io.github.tobinstultiens.setsmith.core.data.resttimer.restTimerStoreFile
import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.Instant

/**
 * A backup carries the rest timer's options and last used duration (settings), never a running timer (TLS-01): the
 * running timer is kept in `no_backup`, outside the files a backup copies and a restore replaces.
 */
@RunWith(AndroidJUnit4::class)
class RestTimerBackupTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun <T> withTimer(block: suspend (DataStoreRestTimerStateRepository) -> T): T =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val store = PreferenceDataStoreFactory.create(scope = scope) { restTimerStoreFile(context) }
                block(DataStoreRestTimerStateRepository(store))
            } finally {
                scope.coroutineContext.job.cancelAndJoin()
            }
        }

    @Test
    fun `the running timer's file is in no_backup and is none of the files a backup copies`() {
        val file = restTimerStoreFile(context).canonicalFile
        assertEquals(context.noBackupFilesDir.canonicalFile, file.parentFile)
        val locations = BackupLocations.of(context)
        assertFalse(file in locations.liveFiles.values.map { it.canonicalFile })
        assertFalse(file == locations.settingsFile.canonicalFile)
    }

    @Test
    fun `a backup made while the timer runs restores the options but no timer`() =
        runBlocking {
            wipeAppData()
            restTimerStoreFile(context).delete()
            val original = TestApp()
            original.populate()
            original.settings.setRestTimerOptions(RestTimerOptions(autoStart = true, beepVolumePercent = 60))
            original.settings.setLastRestSeconds(100)
            withTimer { it.update { RestTimerState.Running(Instant.parse("2026-12-03T18:01:30Z"), 100) } }
            val backup = folder.newFile("running.setsmith")
            assertTrue(original.backups.writeBackup(backup.absolutePath))
            original.stop()

            val (_, entries) = readArchive(backup)
            assertEquals(setOf(BackupArchive.DATABASE_ENTRY, BackupArchive.SETTINGS_ENTRY), entries.keys)

            // A new phone: everything the app kept is gone, the timer's file too (as after uninstalling).
            wipeAppData()
            restTimerStoreFile(context).delete()
            val empty = TestApp()
            assertTrue(empty.backups.prepareRestore(backup.absolutePath) is RestorePreparation.Ready)
            assertTrue(empty.backups.commitRestore())
            empty.stop()

            val restored = TestApp()
            assertEquals(RestoreInstaller.Outcome.INSTALLED, restored.installOutcome)
            assertEquals(
                RestTimerOptions(autoStart = true, beepVolumePercent = 60),
                restored.settings.restTimerOptions.first(),
            )
            assertEquals(100L, restored.settings.lastRestSeconds.first())
            assertFalse(
                restored
                    .snapshot()
                    .settings.keys
                    .any { it in setOf("kind", "end_ms", "remaining_ms") },
            )
            restored.stop()
            assertEquals(RestTimerState.Idle, withTimer { it.state.first() })
        }
}
