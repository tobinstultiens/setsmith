package io.github.tobinstultiens.setsmith.core.domain.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime

class AutomaticBackupRulesTest {
    private val folder = "content://tree/backups"
    private val otherFolder = "content://tree/elsewhere"

    private fun autoName(
        day: Int,
        time: String = "194503",
    ) = "setsmith_autobackup_2026-12-${"%02d".format(day)}_$time.setsmith"

    /** Backups written in the order of [names]: the first has sequence 1, the last is the newest. */
    private fun writtenInOrder(vararg names: String): List<WrittenBackup> =
        names.mapIndexed { index, name ->
            WrittenBackup(folder, FolderDocument("id-$name", name), sequence = index + 1L)
        }

    private fun List<WrittenBackup>.documents() = map { it.document }

    private fun toDelete(
        written: List<WrittenBackup>,
        present: List<FolderDocument>,
    ) = AutomaticBackupRules.backupsToDelete(folder, written, present).map { it.document.name }

    // --- When a backup is due ---

    @Test
    fun `a backup is due one hour after the last change`() {
        val changed = Instant.parse("2026-12-02T18:45:00Z")
        assertEquals(Instant.parse("2026-12-02T19:45:00Z"), AutomaticBackupRules.dueAt(changed))
        assertEquals(Duration.ofHours(1), AutomaticBackupRules.DELAY_AFTER_CHANGE)
    }

    @Test
    fun `a later change pushes the backup back`() {
        val first = AutomaticBackupRules.dueAt(Instant.parse("2026-12-02T18:00:00Z"))
        val second = AutomaticBackupRules.dueAt(Instant.parse("2026-12-02T18:40:00Z"))
        assertTrue(second.isAfter(first))
        assertEquals(Instant.parse("2026-12-02T19:40:00Z"), second)
    }

    // --- Names ---

    @Test
    fun `the name carries the time to the second and has the automatic pattern`() {
        val name = AutomaticBackupRules.fileName(LocalDateTime.parse("2026-12-02T19:45:03"), emptySet())
        assertEquals("setsmith_autobackup_2026-12-02_194503.setsmith", name)
        assertTrue(AutomaticBackupRules.isAutomaticBackupName(name))
    }

    @Test
    fun `a taken name gets a counter and keeps the automatic pattern`() {
        val time = LocalDateTime.parse("2026-12-02T19:45:03")
        val first = AutomaticBackupRules.fileName(time, emptySet())
        val second = AutomaticBackupRules.fileName(time, setOf(first))
        val third = AutomaticBackupRules.fileName(time, setOf(first, second))
        assertEquals("setsmith_autobackup_2026-12-02_194503_2.setsmith", second)
        assertEquals("setsmith_autobackup_2026-12-02_194503_3.setsmith", third)
        assertTrue(AutomaticBackupRules.isAutomaticBackupName(second))
        assertTrue(AutomaticBackupRules.isAutomaticBackupName(third))
    }

    @Test
    fun `manual backups and look-alike names are not automatic backups`() {
        val notAutomatic =
            listOf(
                // Manual backups (DAT-01), with and without a timestamp.
                "setsmith_backup.setsmith",
                "setsmith_backup_2026-12-02_1945.setsmith",
                BackupFileName.at(LocalDateTime.parse("2026-12-02T19:45:00")),
                // Copies and renames by the user or a storage app.
                "setsmith_autobackup_2026-12-02_194503 (1).setsmith",
                "setsmith_autobackup_2026-12-02_194503.setsmith.bak",
                "Copy of setsmith_autobackup_2026-12-02_194503.setsmith",
                "setsmith_autobackup_2026-12-02_194503.setsmith ",
                "SETSMITH_AUTOBACKUP_2026-12-02_194503.setsmith",
                "setsmith_autobackup_2026-12-02_194503.SETSMITH",
                // Wrong shapes of the timestamp or counter.
                "setsmith_autobackup_2026-12-02_1945.setsmith",
                "setsmith_autobackup_2026-12-02.setsmith",
                "setsmith_autobackup_.setsmith",
                "setsmith_autobackup_2026-12-02_194503_0.setsmith",
                "setsmith_autobackup_2026-12-02_194503_1000.setsmith",
                "setsmith_autobackup_2026-12-02_194503_x.setsmith",
                "setsmith_autobackup_2026-12-02_194503.zip",
                "../setsmith_autobackup_2026-12-02_194503.setsmith",
                "sub/setsmith_autobackup_2026-12-02_194503.setsmith",
                // Other files.
                "photo.jpg",
                "",
            )
        for (name in notAutomatic) {
            assertFalse(
                "'$name' must not count as an automatic backup",
                AutomaticBackupRules.isAutomaticBackupName(name),
            )
        }
    }

    // --- Which files may be deleted ---

    @Test
    fun `fewer than five automatic backups are all kept`() {
        val written = writtenInOrder(autoName(1), autoName(2), autoName(3), autoName(4))
        assertEquals(emptyList<String>(), toDelete(written, written.documents()))
    }

    @Test
    fun `exactly five automatic backups are all kept`() {
        val written = writtenInOrder(autoName(1), autoName(2), autoName(3), autoName(4), autoName(5))
        assertEquals(emptyList<String>(), toDelete(written, written.documents()))
    }

    @Test
    fun `a sixth backup removes the oldest one only`() {
        val written = writtenInOrder(autoName(1), autoName(2), autoName(3), autoName(4), autoName(5), autoName(6))
        assertEquals(listOf(autoName(1)), toDelete(written, written.documents()))
    }

    @Test
    fun `many backups are pruned down to the five newest`() {
        val names = (1..9).map { autoName(it) }
        val written = writtenInOrder(*names.toTypedArray())
        assertEquals(names.take(4).reversed(), toDelete(written, written.documents()))
    }

    @Test
    fun `foreign files, manual backups and look-alikes in the folder are never deleted`() {
        val written = writtenInOrder(autoName(1), autoName(2), autoName(3), autoName(4), autoName(5), autoName(6))
        val foreign =
            listOf(
                FolderDocument("f1", "photo.jpg"),
                FolderDocument("f2", "setsmith_backup_2026-11-01_0800.setsmith"),
                FolderDocument("f3", "setsmith_backup.setsmith"),
                // Has the pattern, but was not written by this app (copied from another phone, or made by hand).
                FolderDocument("f4", autoName(1, "000001")),
                FolderDocument("f5", "setsmith_autobackup_2026-12-01_194503 (1).setsmith"),
            )
        val deleted = AutomaticBackupRules.backupsToDelete(folder, written, written.documents() + foreign)
        assertEquals(listOf(autoName(1)), deleted.map { it.document.name })
        assertTrue(deleted.none { it.document in foreign })
    }

    @Test
    fun `a recorded backup that the user renamed or replaced is not deleted`() {
        val written = writtenInOrder(autoName(1), autoName(2), autoName(3), autoName(4), autoName(5), autoName(6))
        val oldest = written.first().document
        // Same id, different name: the user renamed it. Same name, different id: another file now has the name.
        val renamed = written.documents().drop(1) + oldest.copy(name = "keep me.setsmith")
        val replaced = written.documents().drop(1) + oldest.copy(id = "someone-else")
        assertEquals(emptyList<String>(), toDelete(written, renamed))
        assertEquals(emptyList<String>(), toDelete(written, replaced))
    }

    @Test
    fun `a recorded name that is not an automatic backup's is never deleted`() {
        // The storage app adjusted the name when the file was created, so it lost the pattern.
        val written =
            writtenInOrder(
                "setsmith_autobackup_2026-12-01_194503 (1).setsmith",
                autoName(2),
                autoName(3),
                autoName(4),
                autoName(5),
                autoName(6),
            )
        assertEquals(emptyList<String>(), toDelete(written, written.documents()))
    }

    @Test
    fun `backups recorded for another folder are not deleted from this one`() {
        val here = writtenInOrder(autoName(2), autoName(3), autoName(4), autoName(5), autoName(6))
        val there = WrittenBackup(otherFolder, FolderDocument("id-other", autoName(1)), sequence = 0)
        val present = here.documents() + there.document
        assertEquals(emptyList<String>(), toDelete(listOf(there) + here, present))
    }

    @Test
    fun `backups the user already deleted do not count among the five kept`() {
        val written = writtenInOrder(autoName(1), autoName(2), autoName(3), autoName(4), autoName(5), autoName(6))
        // The user deleted the newest but one; the five newest that are still there are kept.
        val present = written.documents().filter { it.name != autoName(5) }
        assertEquals(emptyList<String>(), toDelete(written, present))
    }

    @Test
    fun `the order of writing decides, not the time in the name, when the clock was set back`() {
        // Written in this order; the clock went back a year between the third and the fourth backup.
        val written =
            writtenInOrder(
                "setsmith_autobackup_2026-12-01_100000.setsmith",
                "setsmith_autobackup_2026-12-02_100000.setsmith",
                "setsmith_autobackup_2026-12-03_100000.setsmith",
                "setsmith_autobackup_2025-12-04_100000.setsmith",
                "setsmith_autobackup_2025-12-05_100000.setsmith",
                "setsmith_autobackup_2025-12-06_100000.setsmith",
                "setsmith_autobackup_2025-12-07_100000.setsmith",
            )
        // The two written first go, although their names look newer than the rest.
        assertEquals(
            listOf("setsmith_autobackup_2026-12-02_100000.setsmith", "setsmith_autobackup_2026-12-01_100000.setsmith"),
            toDelete(written, written.documents()),
        )
    }

    @Test
    fun `the order of the record and of the listing do not matter`() {
        val written = writtenInOrder(autoName(1), autoName(2), autoName(3), autoName(4), autoName(5), autoName(6))
        assertEquals(listOf(autoName(1)), toDelete(written.shuffled(), written.documents().shuffled()))
    }

    @Test
    fun `a document recorded twice counts once, at its latest record`() {
        val written = writtenInOrder(autoName(1), autoName(2), autoName(3), autoName(4), autoName(5))
        val again = written.first().copy(sequence = 99)
        assertEquals(emptyList<String>(), toDelete(written + again, written.documents()))
    }

    @Test
    fun `an empty record deletes nothing`() {
        val present = (1..9).map { FolderDocument("id-$it", autoName(it)) }
        assertEquals(emptyList<String>(), toDelete(emptyList(), present))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `at least one backup is always kept`() {
        AutomaticBackupRules.backupsToDelete(folder, emptyList(), emptyList(), keep = 0)
    }

    @Test
    fun `records of files that are gone or of another folder are stale`() {
        val written = writtenInOrder(autoName(1), autoName(2), autoName(3))
        val elsewhere = WrittenBackup(otherFolder, FolderDocument("x", autoName(4)), 4)
        val present = written.documents().drop(1) + elsewhere.document
        assertEquals(
            listOf(written.first(), elsewhere),
            AutomaticBackupRules.staleRecords(folder, written + elsewhere, present),
        )
    }

    // --- Documents of interrupted runs ---

    @Test
    fun `an unfinished document of this app may be deleted`() {
        val pending = PendingBackup(folder, FolderDocument("p", autoName(7)))
        assertTrue(AutomaticBackupRules.mayDeletePending(pending, folder, listOf(pending.document), emptyList()))
    }

    @Test
    fun `an unfinished document is kept if renamed, gone, foreign-named, verified or in another folder`() {
        val document = FolderDocument("p", autoName(7))
        val pending = PendingBackup(folder, document)
        val rules = AutomaticBackupRules
        assertFalse(rules.mayDeletePending(pending, folder, listOf(document.copy(name = "mine.setsmith")), emptyList()))
        assertFalse(rules.mayDeletePending(pending, folder, emptyList(), emptyList()))
        val foreign = PendingBackup(folder, FolderDocument("p", "notes.txt"))
        assertFalse(rules.mayDeletePending(foreign, folder, listOf(foreign.document), emptyList()))
        val verified = listOf(WrittenBackup(folder, document, 1))
        assertFalse(rules.mayDeletePending(pending, folder, listOf(document), verified))
        assertFalse(rules.mayDeletePending(pending, otherFolder, listOf(document), emptyList()))
    }

    // --- What the user is told ---

    private val chosen = BackupFolder(folder, "Backups")
    private val earlier = Instant.parse("2026-12-01T19:45:00Z")
    private val now = Instant.parse("2026-12-02T19:45:00Z")

    @Test
    fun `without a folder automatic backup is not set up`() {
        assertEquals(AutomaticBackupHealth.NotSetUp, AutomaticBackupRules.health(AutomaticBackupStatus()))
    }

    @Test
    fun `a new folder has no backup yet`() {
        assertEquals(AutomaticBackupHealth.NoBackupYet, AutomaticBackupRules.health(AutomaticBackupStatus(chosen)))
    }

    @Test
    fun `the last run's time and result are reported`() {
        val succeeded =
            AutomaticBackupStatus(
                chosen,
                AutomaticBackupAttempt(now, AutomaticBackupOutcome.WRITTEN),
                lastSuccessAt = now,
            )
        assertEquals(AutomaticBackupHealth.Succeeded(now), AutomaticBackupRules.health(succeeded))

        val failed =
            AutomaticBackupStatus(chosen, AutomaticBackupAttempt(now, AutomaticBackupOutcome.WRITE_FAILED), earlier)
        assertEquals(
            AutomaticBackupHealth.Failed(now, earlier, willRetry = false),
            AutomaticBackupRules.health(failed),
        )
    }

    @Test
    fun `a failed backup is reported as retried only while a run is waiting or running`() {
        val failed =
            AutomaticBackupStatus(chosen, AutomaticBackupAttempt(now, AutomaticBackupOutcome.WRITE_FAILED), earlier)
        val retryAt = now.plusSeconds(300)
        assertEquals(
            AutomaticBackupHealth.Failed(now, earlier, willRetry = true),
            AutomaticBackupRules.health(failed, schedule = AutomaticBackupSchedule(nextRunAt = retryAt)),
        )
        assertEquals(
            AutomaticBackupHealth.Failed(now, earlier, willRetry = true),
            AutomaticBackupRules.health(failed, schedule = AutomaticBackupSchedule(running = true)),
        )
        // The worker gave up: nothing waits until the next logged set or "Back up now".
        assertEquals(
            AutomaticBackupHealth.Failed(now, earlier, willRetry = false),
            AutomaticBackupRules.health(failed, schedule = AutomaticBackupSchedule()),
        )
    }

    @Test
    fun `the same folder chosen again still shows its last saved backup`() {
        assertEquals(
            AutomaticBackupHealth.Succeeded(earlier),
            AutomaticBackupRules.health(AutomaticBackupStatus(chosen, lastAttempt = null, lastSuccessAt = earlier)),
        )
    }

    @Test
    fun `a lost folder or permission is a problem until the user acts`() {
        val missing =
            AutomaticBackupStatus(chosen, AutomaticBackupAttempt(now, AutomaticBackupOutcome.FOLDER_MISSING), earlier)
        assertEquals(
            AutomaticBackupHealth.FolderUnavailable(FolderProblem.MISSING, earlier),
            AutomaticBackupRules.health(missing),
        )
        val revoked = AutomaticBackupStatus(chosen, AutomaticBackupAttempt(now, AutomaticBackupOutcome.PERMISSION_LOST))
        assertEquals(
            AutomaticBackupHealth.FolderUnavailable(FolderProblem.PERMISSION_LOST, null),
            AutomaticBackupRules.health(revoked),
        )
    }

    @Test
    fun `a problem found now counts even after a successful backup`() {
        val succeeded =
            AutomaticBackupStatus(chosen, AutomaticBackupAttempt(earlier, AutomaticBackupOutcome.WRITTEN), earlier)
        assertEquals(
            AutomaticBackupHealth.FolderUnavailable(FolderProblem.PERMISSION_LOST, earlier),
            AutomaticBackupRules.health(succeeded, currentProblem = FolderProblem.PERMISSION_LOST),
        )
    }
}
