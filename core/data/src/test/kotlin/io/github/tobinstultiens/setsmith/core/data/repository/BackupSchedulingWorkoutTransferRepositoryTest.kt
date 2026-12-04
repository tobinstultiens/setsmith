package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.domain.backup.FakeAutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutMove
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTransfer
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogRequest
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogResult
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogSet
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMovePlan
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMoveResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTransferRepository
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

/**
 * Copying and moving a workout (LOG-08) and logging a routine day (RTN-03) reschedule the automatic backup (DAT-02)
 * like any change to sets.
 */
@RunWith(AndroidJUnit4::class)
class BackupSchedulingWorkoutTransferRepositoryTest {
    private val source = LocalDate.parse("2026-11-30")
    private val target = LocalDate.parse("2026-12-02")
    private val rule = RecordRule { _, _ -> emptySet() }

    private fun logged() =
        FakeWorkoutRepository(
            initialSets =
                listOf(
                    WorkoutSet(id = 1, exerciseId = 1, date = source, order = 1, weightKg = 100.0, reps = 5),
                ),
            initialComments = listOf(WorkoutComment(source, "Heavy")),
        )

    private fun copyOf(workouts: FakeWorkoutRepository): WorkoutCopyRequest {
        val day = workouts.allSets
        return WorkoutCopyRequest(source, target, day, WorkoutTransfer.wholeDay(day))
    }

    private fun logOf(): RoutineLogRequest =
        RoutineLogRequest(target, listOf(RoutineLogSet(1, SetValues(weightKg = 100.0, reps = 5))))

    private fun moveOf(workouts: FakeWorkoutRepository): WorkoutMovePlan =
        WorkoutMove.plan(source, target, workouts.allSets, "Heavy", emptyList(), null)

    @Test
    fun `each copy and move that wrote something pushes the backup back once`() =
        runTest {
            val workouts = logged()
            val scheduler = FakeAutomaticBackupScheduler()
            val transfers =
                BackupSchedulingWorkoutTransferRepository(FakeWorkoutTransferRepository(workouts), scheduler)

            assertTrue(transfers.copySets(copyOf(workouts), rule) is WorkoutCopyResult.Copied)
            assertEquals(1, scheduler.scheduled)
            assertTrue(transfers.copyPreviousWorkout(target.plusDays(1), rule) is WorkoutCopyResult.Copied)
            assertEquals(2, scheduler.scheduled)
            val plan =
                WorkoutMove.plan(
                    source,
                    source.minusDays(1),
                    listOf(workouts.allSets.first()),
                    "Heavy",
                    emptyList(),
                    null,
                )
            assertEquals(WorkoutMoveResult.Moved(plan), transfers.moveWorkout(plan, rule))
            assertEquals(3, scheduler.scheduled)
        }

    @Test
    fun `a refused copy or move changed nothing and schedules nothing`() =
        runTest {
            val workouts = logged()
            val scheduler = FakeAutomaticBackupScheduler()
            val transfers =
                BackupSchedulingWorkoutTransferRepository(FakeWorkoutTransferRepository(workouts), scheduler)

            val stale = copyOf(workouts).copy(seen = emptyList())
            assertEquals(WorkoutCopyResult.SourceChanged, transfers.copySets(stale, rule))
            assertEquals(WorkoutCopyResult.NothingToCopy, transfers.copyPreviousWorkout(source, rule))
            val changed = moveOf(workouts).copy(target = moveOf(workouts).moved)
            assertTrue(transfers.moveWorkout(changed, rule) is WorkoutMoveResult.Changed)
            assertEquals(0, scheduler.scheduled)
            assertEquals(1, workouts.allSets.size)
        }

    @Test
    fun `logging a routine day pushes the backup back once, and logging nothing schedules nothing`() =
        runTest {
            val workouts = logged()
            val scheduler = FakeAutomaticBackupScheduler()
            val transfers =
                BackupSchedulingWorkoutTransferRepository(FakeWorkoutTransferRepository(workouts), scheduler)

            assertTrue(transfers.logRoutineDay(logOf(), rule) is RoutineLogResult.Logged)
            assertEquals(1, scheduler.scheduled)
            assertEquals(RoutineLogResult.NothingToLog, transfers.logRoutineDay(logOf().copy(sets = emptyList()), rule))
            assertEquals(1, scheduler.scheduled)
            assertEquals(2, workouts.allSets.size)
        }

    @Test
    fun `a copy is stored even when scheduling fails`() =
        runTest {
            val workouts = logged()
            val scheduler = FakeAutomaticBackupScheduler().apply { failure = IllegalStateException("No WorkManager") }
            val transfers =
                BackupSchedulingWorkoutTransferRepository(FakeWorkoutTransferRepository(workouts), scheduler)

            assertTrue(transfers.copySets(copyOf(workouts), rule) is WorkoutCopyResult.Copied)
            assertEquals(2, workouts.allSets.size)
        }

    @Test
    fun `reading the workout dates schedules nothing`() =
        runTest {
            val scheduler = FakeAutomaticBackupScheduler()
            val transfers =
                BackupSchedulingWorkoutTransferRepository(FakeWorkoutTransferRepository(logged()), scheduler)

            assertEquals(setOf(source), transfers.observeWorkoutDates().first())
            assertEquals(0, scheduler.scheduled)
        }

    /**
     * Every function of [WorkoutTransferRepository] is called on the wrapper with a write that succeeds. Those not
     * named `get...` or `observe...` change the log and must push the backup back exactly once; reads must not. A
     * write added to the interface but not overridden in the wrapper is passed through by delegation without
     * scheduling, and fails here.
     */
    @Test
    fun `every write of the transfer repository pushes the backup back once and no read does`() {
        val wrong =
            WorkoutTransferRepository::class.java.methods.sortedBy { it.toGenericString() }.mapNotNull { method ->
                val workouts = logged()
                val scheduler = FakeAutomaticBackupScheduler()
                call(
                    BackupSchedulingWorkoutTransferRepository(FakeWorkoutTransferRepository(workouts), scheduler),
                    method,
                    workouts,
                )
                val isRead = method.name.startsWith("get") || method.name.startsWith("observe")
                val expected = if (isRead) 0 else 1
                "${method.name}: scheduled ${scheduler.scheduled}, expected $expected"
                    .takeIf { scheduler.scheduled != expected }
            }
        assertEquals(emptyList<String>(), wrong)
    }

    /** Calls [method] on [target] with a sample value per parameter; a suspend function is run to completion. */
    private fun call(
        target: WorkoutTransferRepository,
        method: Method,
        workouts: FakeWorkoutRepository,
    ) {
        val isSuspend = method.parameterTypes.lastOrNull() == Continuation::class.java
        val types = if (isSuspend) method.parameterTypes.dropLast(1) else method.parameterTypes.toList()
        val arguments = types.map { sample(it, workouts) ?: fail("Add a sample ${it.simpleName} for ${method.name}") }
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
        workouts: FakeWorkoutRepository,
    ): Any? =
        when (type) {
            LocalDate::class.java -> target
            WorkoutCopyRequest::class.java -> copyOf(workouts)
            WorkoutMovePlan::class.java -> moveOf(workouts)
            RoutineLogRequest::class.java -> logOf()
            RecordRule::class.java -> rule
            else -> null
        }
}
