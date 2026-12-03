package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.category
import io.github.tobinstultiens.setsmith.core.data.db.day
import io.github.tobinstultiens.setsmith.core.data.db.exercise
import io.github.tobinstultiens.setsmith.core.data.db.marksAreCurrent
import io.github.tobinstultiens.setsmith.core.data.db.recordRule
import io.github.tobinstultiens.setsmith.core.data.db.set
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRecordMarkRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.RebuildPersonalRecordsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The upgrade path of PRG-02 on the real stack (a database file, the Room repository, the use case the app runs at
 * start): sets logged before the marks existed get their marks at the first start, and later starts leave the
 * marks alone.
 */
@RunWith(AndroidJUnit4::class)
class RecordMarksUpgradeTest {
    private fun TestApp.start() =
        RebuildPersonalRecordsUseCase(RoomRecordMarkRepository(database.workoutSetDao(), database, Dispatchers.IO))

    private suspend fun TestApp.newBench(): Long {
        val category = database.categoryDao().insertAtEnd(category("Test"))
        return database.exerciseDao().insert(exercise(category, "Test bench"))
    }

    private suspend fun TestApp.marks() =
        database
            .workoutSetDao()
            .observeByDate(day)
            .first()
            .map { "${it.weightKg}x${it.reps}=${it.isPersonalRecord}" }

    @Test
    fun `sets without marks get them at the first start and the second start does not rebuild again`() =
        runBlocking {
            wipeAppData()
            val before = TestApp()
            val bench = before.newBench()
            // What an installed app has after the upgrade: sets, every mark false, no stamp in the file.
            before.database.workoutSetDao().insertAtEnd(set(bench, weightKg = 80.0, reps = 8))
            before.database.workoutSetDao().insertAtEnd(set(bench, weightKg = 85.0, reps = 6))
            before.database.workoutSetDao().insertAtEnd(set(bench, weightKg = 60.0, reps = 8))
            assertEquals(listOf("80.0x8=false", "85.0x6=false", "60.0x8=false"), before.marks())
            assertFalse(before.database.marksAreCurrent())
            before.stop()

            val firstStart = TestApp()
            assertTrue(firstStart.start().ifStale())
            assertEquals(listOf("80.0x8=true", "85.0x6=true", "60.0x8=false"), firstStart.marks())
            assertTrue(firstStart.database.marksAreCurrent())
            // Prove that a later start leaves the marks alone: damage one, it must stay damaged.
            val third =
                firstStart.database
                    .workoutSetDao()
                    .observeByDate(day)
                    .first()
                    .last()
            firstStart.database.workoutSetDao().setMarked(listOf(third.id), true)
            firstStart.stop()

            val secondStart = TestApp()
            assertFalse(secondStart.start().ifStale())
            assertEquals(listOf("80.0x8=true", "85.0x6=true", "60.0x8=true"), secondStart.marks())
            // And the explicit "Recalculate personal records" still repairs it.
            assertEquals(1, secondStart.database.workoutSetDao().rebuildAllMarks(recordRule))
            assertEquals(listOf("80.0x8=true", "85.0x6=true", "60.0x8=false"), secondStart.marks())
            secondStart.stop()
        }

    @Test
    fun `a start that was killed before the stamp runs again and changes nothing the second time`() =
        runBlocking {
            wipeAppData()
            val killed = TestApp()
            val bench = killed.newBench()
            killed.database.workoutSetDao().insertAtEnd(set(bench, weightKg = 80.0, reps = 8))
            // The rebuild finished but the process died before the stamp was written.
            killed.database.workoutSetDao().rebuildAllMarks(recordRule)
            assertFalse(killed.database.marksAreCurrent())
            killed.stop()

            val restarted = TestApp()
            assertTrue(restarted.start().ifStale())
            assertEquals(listOf("80.0x8=true"), restarted.marks())
            assertTrue(restarted.database.marksAreCurrent())
            restarted.stop()
        }
}
