package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.domain.backup.FakeAutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.repository.SupersetRepository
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

/** Every change to a superset (LOG-11) reschedules the automatic backup (DAT-02) like any change to the log. */
@RunWith(AndroidJUnit4::class)
class BackupSchedulingSupersetRepositoryTest {
    private val source = LocalDate.parse("2026-11-30")
    private val target = LocalDate.parse("2026-12-02")
    private val rule = RecordRule { _, _ -> emptySet() }
    private val settings = SupersetSettings("Superset 1", CategoryRules.palette[0])

    /** A day with four exercises, the first two of them a superset (id 1). */
    private fun logged(): FakeWorkoutRepository {
        val workouts =
            FakeWorkoutRepository(
                initialSets =
                    (1L..4L).map {
                        WorkoutSet(id = it, exerciseId = it, date = source, order = 1, weightKg = 50.0, reps = 5)
                    },
            )
        workouts.updateSupersets { listOf(Superset(0, source, "Pair", settings.color, true, listOf(1L, 2L))) }
        return workouts
    }

    private fun wrapped(
        workouts: FakeWorkoutRepository,
        scheduler: FakeAutomaticBackupScheduler,
    ) = BackupSchedulingSupersetRepository(FakeSupersetRepository(workouts), scheduler)

    @Test
    fun `each write that changed something pushes the backup back once`() =
        runTest {
            val workouts = logged()
            val scheduler = FakeAutomaticBackupScheduler()
            val supersets = wrapped(workouts, scheduler)

            assertEquals(SupersetWriteResult.Done(1), supersets.addToSuperset(1, listOf(3L)))
            assertEquals(SupersetWriteResult.Done(1), supersets.updateSuperset(1, settings))
            assertEquals(SupersetWriteResult.Done(1), supersets.removeFromSuperset(1, 3))
            val seen = workouts.supersetsOn(source).single()
            assertTrue(supersets.copySuperset(SupersetCopyRequest(seen, target), rule) is WorkoutCopyResult.Copied)
            assertEquals(SupersetWriteResult.Done(null), supersets.dissolveSuperset(1))
            assertTrue(supersets.createSuperset(source, listOf(1L, 2L), settings) is SupersetWriteResult.Done)
            assertEquals(6, scheduler.scheduled)
        }

    @Test
    fun `a refused write changed nothing and schedules nothing`() =
        runTest {
            val workouts = logged()
            val scheduler = FakeAutomaticBackupScheduler()
            val supersets = wrapped(workouts, scheduler)

            assertEquals(SupersetWriteResult.Refused, supersets.createSuperset(source, listOf(1L, 3L), settings))
            assertEquals(SupersetWriteResult.Refused, supersets.updateSuperset(9, settings))
            assertEquals(SupersetWriteResult.Refused, supersets.removeFromSuperset(1, 3))
            assertEquals(SupersetWriteResult.Refused, supersets.dissolveSuperset(9))
            val stale = workouts.supersetsOn(source).single().copy(name = "Old")
            assertEquals(
                WorkoutCopyResult.SourceChanged,
                supersets.copySuperset(SupersetCopyRequest(stale, target), rule),
            )
            assertEquals(0, scheduler.scheduled)
        }

    @Test
    fun `a change is stored even when scheduling fails`() =
        runTest {
            val workouts = logged()
            val scheduler = FakeAutomaticBackupScheduler().apply { failure = IllegalStateException("No WorkManager") }

            assertEquals(SupersetWriteResult.Done(null), wrapped(workouts, scheduler).dissolveSuperset(1))
            assertEquals(emptyList<Superset>(), workouts.allSupersets)
        }

    @Test
    fun `reading supersets schedules nothing`() =
        runTest {
            val scheduler = FakeAutomaticBackupScheduler()
            val supersets = wrapped(logged(), scheduler)

            assertEquals(1, supersets.observeSupersetsOn(source).first().size)
            assertEquals(1, supersets.observeRecentSupersets(target, 20).first().size)
            assertEquals(0, scheduler.scheduled)
        }

    /**
     * Every function of [SupersetRepository] is called on the wrapper with a write that succeeds. Those not named
     * `get...` or `observe...` change the log and must push the backup back exactly once; reads must not. A write
     * added to the interface but not overridden in the wrapper is passed through by delegation without scheduling,
     * and fails here.
     */
    @Test
    fun `every write of the superset repository pushes the backup back once and no read does`() {
        val wrong =
            SupersetRepository::class.java.methods.sortedBy { it.toGenericString() }.mapNotNull { method ->
                val workouts = logged()
                val scheduler = FakeAutomaticBackupScheduler()
                call(wrapped(workouts, scheduler), method, workouts)
                val isRead = method.name.startsWith("get") || method.name.startsWith("observe")
                val expected = if (isRead) 0 else 1
                "${method.name}: scheduled ${scheduler.scheduled}, expected $expected"
                    .takeIf { scheduler.scheduled != expected }
            }
        assertEquals(emptyList<String>(), wrong)
    }

    /** Calls [method] on [target] with a sample value per parameter; a suspend function is run to completion. */
    private fun call(
        target: SupersetRepository,
        method: Method,
        workouts: FakeWorkoutRepository,
    ) {
        val isSuspend = method.parameterTypes.lastOrNull() == Continuation::class.java
        val types = if (isSuspend) method.parameterTypes.dropLast(1) else method.parameterTypes.toList()
        // A remove needs a member that leaves two behind, an add a free exercise: the superset gets three members
        // for a remove and keeps two for an add.
        if (method.name == "removeFromSuperset") {
            runBlocking { FakeSupersetRepository(workouts).addToSuperset(1, listOf(3L)) }
        }
        val arguments =
            types.mapIndexed { index, type ->
                sample(method.name, index, type, workouts) ?: fail("Add a sample ${type.simpleName} for ${method.name}")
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

    private fun sample(
        methodName: String,
        index: Int,
        type: Class<*>,
        workouts: FakeWorkoutRepository,
    ): Any? =
        when {
            type == LocalDate::class.java -> {
                if (methodName == "createSuperset") source else target
            }

            type == Long::class.javaPrimitiveType && index == 0 -> {
                1L
            }

            type == Long::class.javaPrimitiveType -> {
                3L
            }

            type == Int::class.javaPrimitiveType -> {
                20
            }

            type == List::class.java -> {
                if (methodName == "createSuperset") listOf(3L, 4L) else listOf(3L)
            }

            type == SupersetSettings::class.java -> {
                settings
            }

            type == SupersetCopyRequest::class.java -> {
                SupersetCopyRequest(
                    workouts.supersetsOn(source).single(),
                    target,
                )
            }

            type == RecordRule::class.java -> {
                rule
            }

            else -> {
                null
            }
        }
}
