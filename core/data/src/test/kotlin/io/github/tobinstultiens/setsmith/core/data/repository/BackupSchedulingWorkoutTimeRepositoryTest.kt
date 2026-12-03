package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.domain.backup.FakeAutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.TimerStart
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTimeWrite
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTimeRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn

/** Every change to a workout time (LOG-10) reschedules the automatic backup (DAT-02) like any change to the log. */
@RunWith(AndroidJUnit4::class)
class BackupSchedulingWorkoutTimeRepositoryTest {
    private val today = LocalDate.parse("2026-12-02")
    private val tomorrow = today.plusDays(1)
    private val start = TimePoint(Instant.parse("2026-12-02T17:00:00Z"), ZoneOffset.ofHours(1))
    private val end = TimePoint(Instant.parse("2026-12-02T18:00:00Z"), ZoneOffset.ofHours(1))
    private val running = WorkoutTime(today, start)
    private val finished = WorkoutTime(today, start, end)

    /** Today's timer is running. */
    private fun fake() = FakeWorkoutTimeRepository().apply { put(running) }

    @Test
    fun `each write that changed something pushes the backup back once`() =
        runTest {
            val scheduler = FakeAutomaticBackupScheduler()
            val times = BackupSchedulingWorkoutTimeRepository(FakeWorkoutTimeRepository(), scheduler)

            assertEquals(TimerStart.STARTED, times.startWorkoutTime(today, start))
            assertTrue(times.stopWorkoutTime(today, end))
            assertEquals(WorkoutTimeWrite.DONE, times.saveWorkoutTime(running, finished))
            assertTrue(times.deleteWorkoutTime(today, running))
            assertEquals(4, scheduler.scheduled)
        }

    @Test
    fun `a refused write changed nothing and schedules nothing`() =
        runTest {
            val scheduler = FakeAutomaticBackupScheduler()
            val times = BackupSchedulingWorkoutTimeRepository(fake(), scheduler)

            assertEquals(TimerStart.ALREADY_RECORDED, times.startWorkoutTime(today, end))
            assertEquals(TimerStart.OTHER_RUNNING, times.startWorkoutTime(tomorrow, end))
            assertFalse(times.stopWorkoutTime(tomorrow, end))
            assertEquals(WorkoutTimeWrite.CHANGED, times.saveWorkoutTime(finished, seen = null))
            assertEquals(WorkoutTimeWrite.OTHER_RUNNING, times.saveWorkoutTime(WorkoutTime(tomorrow, end), seen = null))
            assertFalse(times.deleteWorkoutTime(today, finished))
            assertEquals(0, scheduler.scheduled)
        }

    @Test
    fun `a change is stored even when scheduling fails`() =
        runTest {
            val stored = fake()
            val scheduler = FakeAutomaticBackupScheduler().apply { failure = IllegalStateException("No WorkManager") }

            assertTrue(BackupSchedulingWorkoutTimeRepository(stored, scheduler).stopWorkoutTime(today, end))
            assertEquals(listOf(finished), stored.all)
        }

    @Test
    fun `reading workout times schedules nothing`() =
        runTest {
            val scheduler = FakeAutomaticBackupScheduler()
            val times = BackupSchedulingWorkoutTimeRepository(fake(), scheduler)

            assertEquals(running, times.observeWorkoutTime(today).first())
            assertEquals(listOf(running), times.observeRunningWorkoutTimes().first())
            assertEquals(listOf(running), times.getWorkoutTimesBetween(today, tomorrow))
            assertEquals(0, scheduler.scheduled)
        }

    /**
     * Every function of [WorkoutTimeRepository] is called on the wrapper with a write that succeeds. Those not named
     * `get...` or `observe...` change the log and must push the backup back exactly once; reads must not. A write
     * added to the interface but not overridden in the wrapper is passed through by delegation without scheduling,
     * and fails here.
     */
    @Test
    fun `every write of the workout time repository pushes the backup back once and no read does`() {
        val wrong =
            // The static `...$default` helper of a default argument is not a function of the interface.
            WorkoutTimeRepository::class.java.methods
                .filterNot { Modifier.isStatic(it.modifiers) }
                .sortedBy { it.toGenericString() }
                .mapNotNull { method ->
                    val scheduler = FakeAutomaticBackupScheduler()
                    call(BackupSchedulingWorkoutTimeRepository(fake(), scheduler), method)
                    val isRead = method.name.startsWith("get") || method.name.startsWith("observe")
                    val expected = if (isRead) 0 else 1
                    "${method.name}: scheduled ${scheduler.scheduled}, expected $expected"
                        .takeIf { scheduler.scheduled != expected }
                }
        assertEquals(emptyList<String>(), wrong)
    }

    /** Calls [method] on [target] with a sample value per parameter; a suspend function is run to completion. */
    private fun call(
        target: WorkoutTimeRepository,
        method: Method,
    ) {
        val isSuspend = method.parameterTypes.lastOrNull() == Continuation::class.java
        val types = if (isSuspend) method.parameterTypes.dropLast(1) else method.parameterTypes.toList()
        val arguments =
            types.mapIndexed { index, type ->
                sample(method.name, index, type) ?: fail("Add a sample ${type.simpleName} for ${method.name}")
            }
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

    /** Arguments with which each write succeeds while today's timer runs. */
    private fun sample(
        methodName: String,
        index: Int,
        type: Class<*>,
    ): Any? =
        when (type) {
            LocalDate::class.java -> if (methodName == "startWorkoutTime") tomorrow else today
            TimePoint::class.java -> end
            Boolean::class.javaPrimitiveType -> true
            WorkoutTime::class.java -> if (methodName == "saveWorkoutTime" && index == 0) finished else running
            else -> null
        }
}
