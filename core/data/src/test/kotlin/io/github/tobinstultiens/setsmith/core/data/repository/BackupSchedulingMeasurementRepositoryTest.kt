package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.domain.backup.FakeAutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeMeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.MeasurementRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.time.LocalDateTime
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn

/** Every change to the body tracker, its goals (BDY-02) included, reschedules the automatic backup (DAT-02). */
@RunWith(AndroidJUnit4::class)
class BackupSchedulingMeasurementRepositoryTest {
    private val morning = LocalDateTime.of(2026, 12, 2, 7, 30)

    /** The built-in measurements and one entry of body weight (id 1) with id 1. */
    private fun fake() =
        FakeMeasurementRepository(
            initialEntries = listOf(MeasurementEntry(1, 1, morning, 81.5)),
        )

    @Test
    fun `setting, changing and clearing a goal each push the backup back once`() =
        runTest {
            val scheduler = FakeAutomaticBackupScheduler()
            val fake = fake()
            val measurements = BackupSchedulingMeasurementRepository(fake, scheduler)

            measurements.setGoal(1, MeasurementGoal.Increase)
            measurements.setGoal(1, MeasurementGoal.SpecificValue(75.0))
            // Saving the same value again records a fresh start value, a change to back up too.
            measurements.setGoal(1, MeasurementGoal.SpecificValue(75.0))
            measurements.setGoal(1, MeasurementGoal.None)
            assertEquals(4, scheduler.scheduled)
            assertEquals(4, fake.goalWrites)
        }

    @Test
    fun `a refused goal changed nothing and schedules nothing`() =
        runTest {
            val scheduler = FakeAutomaticBackupScheduler()
            val fake = fake()
            val measurements = BackupSchedulingMeasurementRepository(fake, scheduler)
            val before = fake.observeMeasurements().first()

            assertFalse(measurements.setGoal(1, MeasurementGoal.SpecificValue(0.0)))
            assertFalse(measurements.setGoal(99, MeasurementGoal.Decrease))
            assertEquals(0, scheduler.scheduled)
            assertEquals(before, fake.observeMeasurements().first())
        }

    @Test
    fun `a change is stored even when scheduling fails`() =
        runTest {
            val scheduler = FakeAutomaticBackupScheduler().apply { failure = IllegalStateException("No WorkManager") }
            val fake = fake()

            assertEquals(
                true,
                BackupSchedulingMeasurementRepository(fake, scheduler).setGoal(2, MeasurementGoal.Decrease),
            )
            assertEquals(
                MeasurementGoal.Decrease,
                fake
                    .observeMeasurements()
                    .first()
                    .single { it.id == 2L }
                    .goal,
            )
        }

    /**
     * Every function of [MeasurementRepository] is called on the wrapper with a write that succeeds. Those not named
     * `get...` or `observe...` change the user's data and must push the backup back exactly once; reads must not. A
     * write added to the interface but not overridden in the wrapper is passed through by delegation without
     * scheduling, and fails here.
     */
    @Test
    fun `every write of the measurement repository pushes the backup back once and no read does`() {
        val wrong =
            MeasurementRepository::class.java.methods
                // The static `...$default` helper of a default argument is not a function of the interface.
                .filterNot { Modifier.isStatic(it.modifiers) }
                .sortedBy { it.toGenericString() }
                .mapNotNull { method ->
                    val scheduler = FakeAutomaticBackupScheduler()
                    call(BackupSchedulingMeasurementRepository(fake(), scheduler), method)
                    val isRead = method.name.startsWith("get") || method.name.startsWith("observe")
                    val expected = if (isRead) 0 else 1
                    "${method.name}: scheduled ${scheduler.scheduled}, expected $expected"
                        .takeIf { scheduler.scheduled != expected }
                }
        assertEquals(emptyList<String>(), wrong)
    }

    /** Calls [method] on [target] with a sample value per parameter; a suspend function is run to completion. */
    private fun call(
        target: MeasurementRepository,
        method: Method,
    ) {
        val isSuspend = method.parameterTypes.lastOrNull() == Continuation::class.java
        val types = if (isSuspend) method.parameterTypes.dropLast(1) else method.parameterTypes.toList()
        val arguments =
            types.map { type ->
                sample(type) ?: fail("Add a sample ${type.simpleName} for ${method.name}")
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

    private fun sample(type: Class<*>): Any? =
        when (type) {
            Long::class.javaPrimitiveType -> 1L
            Boolean::class.javaPrimitiveType -> true
            String::class.java -> "Resting pulse"
            MeasurementUnit::class.java -> MeasurementUnit.CUSTOM
            List::class.java -> listOf(2L, 1L)
            MeasurementGoal::class.java -> MeasurementGoal.SpecificValue(75.0)
            MeasurementEntry::class.java -> MeasurementEntry(measurementId = 1, dateTime = morning, value = 80.0)
            else -> null
        }
}
