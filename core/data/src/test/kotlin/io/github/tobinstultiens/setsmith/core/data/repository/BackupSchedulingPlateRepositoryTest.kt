package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.domain.backup.FakeAutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.calc.DefaultPlates
import io.github.tobinstultiens.setsmith.core.domain.model.Plate
import io.github.tobinstultiens.setsmith.core.domain.repository.FakePlateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.PlateRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn

/** Every change to the plates (TLS-03) reschedules the automatic backup (DAT-02). */
@RunWith(AndroidJUnit4::class)
class BackupSchedulingPlateRepositoryTest {
    private val custom =
        Plate(weight = 7.5, unit = UnitSystem.METRIC, color = DefaultPlates.kilograms[0].color, quantity = 2)

    /** The default plates and one custom plate, 7.5 kg, with the last id. */
    private fun fake() = FakePlateRepository(DefaultPlates.all + custom)

    private val customId = DefaultPlates.all.size + 1L

    @Test
    fun `each write that changed something pushes the backup back once`() =
        runTest {
            val scheduler = FakeAutomaticBackupScheduler()
            val plates = BackupSchedulingPlateRepository(fake(), scheduler)

            val added = plates.addPlate(custom.copy(weight = 3.0))!!
            plates.updatePlate(
                plates
                    .observePlates()
                    .first()
                    .single { it.id == added }
                    .copy(quantity = 4),
            )
            plates.deletePlate(added)
            plates.restoreDefaults(UnitSystem.IMPERIAL)
            assertEquals(4, scheduler.scheduled)
        }

    @Test
    fun `a refused write changed nothing and schedules nothing`() =
        runTest {
            val scheduler = FakeAutomaticBackupScheduler()
            val fake = fake()
            val plates = BackupSchedulingPlateRepository(fake, scheduler)
            val before = fake.all

            assertNull(plates.addPlate(custom.copy(weight = 0.0)))
            assertNull(plates.addPlate(custom.copy(weight = 20.0)))
            assertFalse(plates.updatePlate(custom.copy(id = customId, quantity = -1)))
            assertFalse(plates.updatePlate(custom.copy(id = 99)))
            assertFalse(plates.deletePlate(1))
            assertFalse(plates.deletePlate(99))
            assertEquals(0, scheduler.scheduled)
            assertEquals(before, fake.all)
        }

    @Test
    fun `a change is stored even when scheduling fails`() =
        runTest {
            val scheduler = FakeAutomaticBackupScheduler().apply { failure = IllegalStateException("No WorkManager") }
            val fake = fake()

            assertEquals(true, BackupSchedulingPlateRepository(fake, scheduler).deletePlate(customId))
            assertEquals(DefaultPlates.all.size, fake.all.size)
        }

    /**
     * Every function of [PlateRepository] is called on the wrapper with a write that succeeds. Those not named
     * `get...` or `observe...` change the user's data and must push the backup back exactly once; reads must not. A
     * write added to the interface but not overridden in the wrapper is passed through by delegation without
     * scheduling, and fails here.
     */
    @Test
    fun `every write of the plate repository pushes the backup back once and no read does`() {
        val wrong =
            PlateRepository::class.java.methods.sortedBy { it.toGenericString() }.mapNotNull { method ->
                val scheduler = FakeAutomaticBackupScheduler()
                call(BackupSchedulingPlateRepository(fake(), scheduler), method)
                val isRead = method.name.startsWith("get") || method.name.startsWith("observe")
                val expected = if (isRead) 0 else 1
                "${method.name}: scheduled ${scheduler.scheduled}, expected $expected"
                    .takeIf { scheduler.scheduled != expected }
            }
        assertEquals(emptyList<String>(), wrong)
    }

    /** Calls [method] on [target] with a sample value per parameter; a suspend function is run to completion. */
    private fun call(
        target: PlateRepository,
        method: Method,
    ) {
        val isSuspend = method.parameterTypes.lastOrNull() == Continuation::class.java
        val types = if (isSuspend) method.parameterTypes.dropLast(1) else method.parameterTypes.toList()
        val arguments =
            types.map { type ->
                sample(method.name, type) ?: fail("Add a sample ${type.simpleName} for ${method.name}")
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
        type: Class<*>,
    ): Any? =
        when (type) {
            Plate::class.java -> {
                if (methodName == "addPlate") custom.copy(weight = 3.0) else custom.copy(id = customId, quantity = 6)
            }

            Long::class.javaPrimitiveType -> {
                customId
            }

            UnitSystem::class.java -> {
                UnitSystem.METRIC
            }

            else -> {
                null
            }
        }
}
