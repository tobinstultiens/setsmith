package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.domain.backup.FakeAutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeHistoryDeletionRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.HistoryDeletionRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.time.LocalDate
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn

/** A bulk delete of workout history reschedules the automatic backup (DAT-02) like any change to sets; reading does not. */
@RunWith(AndroidJUnit4::class)
class BackupSchedulingHistoryDeletionRepositoryTest {
    private val day = LocalDate.parse("2026-12-02")
    private val rule = RecordRule { _, _ -> emptySet() }

    private fun history() =
        FakeWorkoutRepository(
            initialSets = listOf(WorkoutSet(id = 1, exerciseId = 1, date = day, weightKg = 100.0, reps = 5)),
            initialComments = listOf(WorkoutComment(day, "Good session")),
        )

    @Test
    fun `a delete pushes the backup back once`() =
        runTest {
            val stored = history()
            val scheduler = FakeAutomaticBackupScheduler()
            val deletions = BackupSchedulingHistoryDeletionRepository(FakeHistoryDeletionRepository(stored), scheduler)
            val shown = deletions.observeCounts(HistoryScope.All).first()

            assertEquals(HistoryDeletion.Deleted(shown), deletions.deleteIfCountsAre(HistoryScope.All, shown, rule))

            assertEquals(1, scheduler.scheduled)
            assertTrue(stored.allSets.isEmpty())
        }

    @Test
    fun `a delete that removed nothing because the counts changed schedules nothing`() =
        runTest {
            val scheduler = FakeAutomaticBackupScheduler()
            val deletions =
                BackupSchedulingHistoryDeletionRepository(FakeHistoryDeletionRepository(history()), scheduler)

            val result = deletions.deleteIfCountsAre(HistoryScope.All, HistoryCounts.None, rule)

            assertTrue(result is HistoryDeletion.Changed)
            assertEquals(0, scheduler.scheduled)
        }

    @Test
    fun `the delete is stored even when scheduling fails`() =
        runTest {
            val stored = history()
            val scheduler = FakeAutomaticBackupScheduler().apply { failure = IllegalStateException("No WorkManager") }
            val deletions = BackupSchedulingHistoryDeletionRepository(FakeHistoryDeletionRepository(stored), scheduler)
            val shown = deletions.observeCounts(HistoryScope.All).first()

            assertEquals(HistoryDeletion.Deleted(shown), deletions.deleteIfCountsAre(HistoryScope.All, shown, rule))
            assertTrue(stored.allSets.isEmpty())
        }

    /**
     * Every function of [HistoryDeletionRepository] is called on the wrapper with a delete that removes something.
     * Those not named `observe...` change the log and must push the backup back; reads must not. A write added to
     * the interface but not overridden in the wrapper is passed through by delegation without scheduling, and fails
     * here.
     */
    @Test
    fun `every write of the history deletion repository pushes the backup back and no read does`() {
        val wrong =
            HistoryDeletionRepository::class.java.methods.sortedBy { it.toGenericString() }.mapNotNull { method ->
                val stored = FakeHistoryDeletionRepository(history())
                val shown = runBlocking { stored.observeCounts(HistoryScope.All).first() }
                val scheduler = FakeAutomaticBackupScheduler()
                call(BackupSchedulingHistoryDeletionRepository(stored, scheduler), method, shown)
                val expected = if (method.name.startsWith("observe")) 0 else 1
                "${method.name}: scheduled ${scheduler.scheduled}, expected $expected"
                    .takeIf { scheduler.scheduled != expected }
            }
        assertEquals(emptyList<String>(), wrong)
    }

    /** Calls [method] on [target] with a sample value per parameter; a suspend function is run to completion. */
    private fun call(
        target: HistoryDeletionRepository,
        method: Method,
        shown: HistoryCounts,
    ) {
        val isSuspend = method.parameterTypes.lastOrNull() == Continuation::class.java
        val types = if (isSuspend) method.parameterTypes.dropLast(1) else method.parameterTypes.toList()
        val arguments = types.map { sample(it, shown) ?: fail("Add a sample ${it.simpleName} for ${method.name}") }
        try {
            if (isSuspend) {
                runBlocking {
                    suspendCoroutineUninterceptedOrReturn<Any?> { continuation ->
                        method.invoke(target, *arguments.toTypedArray(), continuation)
                    }
                }
            } else {
                method.invoke(target, *arguments.toTypedArray())
            }
        } catch (failure: InvocationTargetException) {
            throw failure.targetException
        }
    }

    private fun sample(
        type: Class<*>,
        shown: HistoryCounts,
    ): Any? =
        when (type) {
            HistoryScope::class.java -> HistoryScope.All
            HistoryCounts::class.java -> shown
            RecordRule::class.java -> rule
            else -> null
        }
}
