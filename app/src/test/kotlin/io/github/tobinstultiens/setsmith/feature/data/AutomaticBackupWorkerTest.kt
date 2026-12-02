package io.github.tobinstultiens.setsmith.feature.data

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupOutcome
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupRules
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupFolder
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderProblem
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeAutomaticBackupStateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeBackupFolderRepository
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.RunAutomaticBackupUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Duration
import java.util.UUID
import javax.inject.Provider

/**
 * The automatic backup worker and its scheduling (DAT-02), with WorkManager's test helpers and fake storage: a change
 * schedules a backup an hour later, a later change pushes it back, it runs without any screen, re-enqueueing keeps
 * one backup, a failure deletes nothing and a success keeps the five newest; a lost folder or permission notifies.
 */
@RunWith(RobolectricTestRunner::class)
class AutomaticBackupWorkerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val folderUri = "content://tree/backups"
    private val clock = MutableClock("2026-12-02T19:45:03Z")
    private val state = FakeAutomaticBackupStateRepository(BackupFolder(folderUri, "Backups"))
    private val folders = FakeBackupFolderRepository().apply { put(folderUri, "holiday.jpg") }
    private val manual = "setsmith_backup_2026-11-30_1800.setsmith"
    private val factory =
        SetsmithWorkerFactory(
            Provider { RunAutomaticBackupUseCase(state, folders, clock) },
            Provider { BackupNotifier(context) },
        )
    private lateinit var workManager: WorkManager
    private lateinit var scheduler: WorkManagerBackupScheduler

    @Before
    fun setUp() {
        val configuration =
            Configuration
                .Builder()
                .setExecutor(SynchronousExecutor())
                .setTaskExecutor(SynchronousExecutor())
                .setWorkerFactory(factory)
                .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration)
        workManager = WorkManager.getInstance(context)
        scheduler = WorkManagerBackupScheduler(context, state)
        folders.put(folderUri, manual, content = "manual")
        shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun works(): List<WorkInfo> =
        workManager.getWorkInfosForUniqueWork(WorkManagerBackupScheduler.WORK_NAME).get()

    private fun waiting(): WorkInfo = works().single { !it.state.isFinished }

    /** The work's final state, or null once a replacement removed it. */
    private fun awaitFinished(id: UUID): WorkInfo.State? {
        repeat(AWAIT_TRIES) {
            shadowOf(Looper.getMainLooper()).idle()
            val state = workManager.getWorkInfoById(id).get()?.state
            if (state == null || state.isFinished) return state
            Thread.sleep(AWAIT_STEP_MILLIS)
        }
        error("Work $id did not finish")
    }

    /** A replaced request is cancelled and removed; either way it never runs. */
    private fun assertReplaced(id: UUID) {
        val state = workManager.getWorkInfoById(id).get()?.state
        assertTrue("replaced work is $state", state == null || state == WorkInfo.State.CANCELLED)
    }

    /** Lets the waiting backup's delay pass, as JobScheduler would an hour later, and waits for it. */
    private fun runWaitingBackup(): WorkInfo.State? {
        val id = waiting().id
        checkNotNull(WorkManagerTestInitHelper.getTestDriver(context)).setInitialDelayMet(id)
        return awaitFinished(id)
    }

    private fun automaticNames() = folders.names(folderUri).filter { AutomaticBackupRules.isAutomaticBackupName(it) }

    private fun notifications(): List<Notification> =
        shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications

    private fun notificationText(): String? =
        notifications()
            .singleOrNull()
            ?.extras
            ?.getCharSequence(Notification.EXTRA_TEXT)
            ?.toString()

    /** Five automatic backups written earlier, oldest first. */
    private fun seedFiveOldBackups(): List<String> =
        (1..5).map { day ->
            val name = "setsmith_autobackup_2026-11-0${day}_194503.setsmith"
            val document = folders.put(folderUri, name, content = FakeBackupFolderRepository.COMPLETE)
            state.seedWritten(folderUri, document, sequence = day.toLong())
            name
        }

    private suspend fun runWorker(attempt: Int = 0): ListenableWorker.Result =
        TestListenableWorkerBuilder<AutomaticBackupWorker>(context)
            .setWorkerFactory(factory)
            .setRunAttemptCount(attempt)
            .build()
            .doWork()

    @Test
    fun `a logged set schedules a backup about an hour later, and nothing is written before`() =
        runBlocking {
            scheduler.scheduleAfterChange()

            val work = waiting()
            assertEquals(WorkInfo.State.ENQUEUED, work.state)
            assertEquals(AutomaticBackupRules.DELAY_AFTER_CHANGE.toMillis(), work.initialDelayMillis)
            assertEquals(emptyList<String>(), automaticNames())
        }

    @Test
    fun `a later set pushes the backup back and replaces the waiting one`() =
        runBlocking {
            scheduler.scheduleAfterChange()
            val first = waiting()
            Thread.sleep(5)
            scheduler.scheduleAfterChange()

            val second = waiting()
            assertTrue(first.id != second.id)
            assertReplaced(first.id)
            assertTrue(second.nextScheduleTimeMillis >= first.nextScheduleTimeMillis)
            assertEquals(1, works().count { !it.state.isFinished })
        }

    @Test
    fun `when due the backup runs in the background without any screen`() =
        runBlocking {
            scheduler.scheduleAfterChange()

            assertEquals(WorkInfo.State.SUCCEEDED, runWaitingBackup())

            assertEquals(listOf("setsmith_autobackup_2026-12-02_194503.setsmith"), automaticNames())
            assertEquals(AutomaticBackupOutcome.WRITTEN, state.value.lastAttempt?.outcome)
            assertTrue(notifications().isEmpty())
        }

    @Test
    fun `re-enqueueing many times still writes one backup`() =
        runBlocking {
            repeat(4) { scheduler.scheduleAfterChange() }
            assertEquals(1, works().count { !it.state.isFinished })

            runWaitingBackup()

            assertEquals(1, automaticNames().size)
            assertTrue(works().all { it.state.isFinished })
        }

    @Test
    fun `back up now runs at once through the same work and replaces a waiting backup`() =
        runBlocking {
            scheduler.scheduleAfterChange()
            val waitingBefore = waiting()
            scheduler.runNow()

            // No delay: it runs at once, without a test driver letting time pass.
            assertReplaced(waitingBefore.id)
            val now = works().single { it.id != waitingBefore.id }
            assertEquals(0L, now.initialDelayMillis)
            assertEquals(WorkInfo.State.SUCCEEDED, awaitFinished(now.id))
            assertEquals(1, automaticNames().size)
        }

    @Test
    fun `without a folder nothing is scheduled and the worker writes nothing`() =
        runBlocking {
            state.setFolder(null)
            scheduler.scheduleAfterChange()
            assertEquals(emptyList<WorkInfo>(), works())
            assertEquals(ListenableWorker.Result.success(), runWorker())
            assertEquals(emptyList<String>(), automaticNames())
        }

    @Test
    fun `a success keeps the five newest automatic backups and leaves other files alone`() =
        runBlocking {
            val old = seedFiveOldBackups()

            assertEquals(ListenableWorker.Result.success(), runWorker())

            assertEquals(old.drop(1) + "setsmith_autobackup_2026-12-02_194503.setsmith", automaticNames())
            assertEquals("manual", folders.contents(folderUri)[manual])
            assertTrue("holiday.jpg" in folders.names(folderUri))
        }

    @Test
    fun `a failure is retried, leaves old backups alone, and notifies after the last attempt`() =
        runBlocking {
            val old = seedFiveOldBackups()
            val before = folders.contents(folderUri)
            folders.writeSucceeds = false

            assertEquals(ListenableWorker.Result.retry(), runWorker(attempt = 0))
            assertEquals(ListenableWorker.Result.retry(), runWorker(attempt = 1))
            assertTrue(notifications().isEmpty())
            assertEquals(ListenableWorker.Result.failure(), runWorker(attempt = AutomaticBackupWorker.MAX_ATTEMPTS - 1))

            assertEquals(before, folders.contents(folderUri))
            assertEquals(old, automaticNames())
            assertEquals(
                "The automatic backup could not be written. Open Settings, Backup and restore to check the folder.",
                notificationText(),
            )
        }

    @Test
    fun `a folder that is gone is reported by a notification at once and nothing is deleted`() =
        runBlocking {
            seedFiveOldBackups()
            folders.removeFolder(folderUri)

            assertEquals(ListenableWorker.Result.success(), runWorker())

            assertEquals(AutomaticBackupOutcome.FOLDER_MISSING, state.value.lastAttempt?.outcome)
            assertTrue(folders.deleted.isEmpty())
            assertEquals(
                "The backup folder can no longer be found. Open Settings, Backup and restore to choose a folder.",
                notificationText(),
            )
        }

    @Test
    fun `a revoked permission is reported by a notification and the next success clears it`() =
        runBlocking {
            folders.problem = FolderProblem.PERMISSION_LOST

            runWorker()
            assertEquals(
                "Setsmith may no longer write to the backup folder. " +
                    "Open Settings, Backup and restore to choose it again.",
                notificationText(),
            )

            folders.problem = null
            runWorker()
            assertTrue(notifications().isEmpty())
        }

    @Test
    fun `without the notification permission the problem is only stored for the screen`() =
        runBlocking {
            shadowOf(context as Application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
            folders.problem = FolderProblem.PERMISSION_LOST

            runWorker()

            assertTrue(notifications().isEmpty())
            assertEquals(AutomaticBackupOutcome.PERMISSION_LOST, state.value.lastAttempt?.outcome)
        }

    @Test
    fun `a run cancelled by a new set leaves no partial file`() =
        runBlocking {
            seedFiveOldBackups()
            val before = folders.contents(folderUri)
            folders.writeGate = CompletableDeferred()
            scheduler.runNow()
            val running = works().single()
            awaitUntil { state.pending != null }
            assertEquals(WorkInfo.State.RUNNING, workManager.getWorkInfoById(running.id).get()?.state)

            // A set logged meanwhile replaces the running backup.
            scheduler.scheduleAfterChange()
            awaitFinished(running.id)
            assertReplaced(running.id)
            awaitUntil { state.pending == null }

            assertEquals(before, folders.contents(folderUri))
            assertEquals(5, state.writtenBackups().size)
            assertEquals(Duration.ofHours(1).toMillis(), waiting().initialDelayMillis)
        }

    private fun awaitUntil(condition: () -> Boolean) {
        repeat(AWAIT_TRIES) {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            Thread.sleep(AWAIT_STEP_MILLIS)
        }
        error("Condition not met in time")
    }

    private companion object {
        const val AWAIT_TRIES = 400
        const val AWAIT_STEP_MILLIS = 25L
    }
}
