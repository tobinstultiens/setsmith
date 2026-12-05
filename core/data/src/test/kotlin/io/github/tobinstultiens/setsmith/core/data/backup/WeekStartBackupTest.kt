package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/** GAP-07: a backup carries "Phone default" as such, and an explicit day as that day. */
@RunWith(AndroidJUnit4::class)
class WeekStartBackupTest {
    @get:Rule
    val folder = TemporaryFolder()

    /** Backs [choice] up, restores it on a new "phone" whose own choice is [onNewPhone], and reads what is there. */
    private fun restoreChoice(
        choice: WeekStart?,
        onNewPhone: WeekStart?,
    ): WeekStart? =
        runBlocking {
            val original = TestApp()
            original.settings.setWeekStart(choice)
            val backup = folder.newFile("setsmith_backup.setsmith")
            assertTrue(original.backups.writeBackup(backup.absolutePath))
            original.stop()

            wipeAppData()
            val phone = TestApp()
            phone.settings.setWeekStart(onNewPhone)
            phone.backups.prepareRestore(backup.absolutePath)
            assertTrue(phone.backups.commitRestore())
            phone.stop()

            val restored = TestApp()
            val result = restored.settings.weekStartChoice.first()
            restored.stop()
            result
        }

    @Test
    fun `phone default is restored as phone default, not as the day it meant on the old phone`() {
        assertEquals(null, restoreChoice(choice = null, onNewPhone = WeekStart.FRIDAY))
    }

    @Test
    fun `an explicit day is restored as that day`() {
        assertEquals(WeekStart.SATURDAY, restoreChoice(choice = WeekStart.SATURDAY, onNewPhone = null))
    }
}
