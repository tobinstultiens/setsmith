package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.domain.backup.FakeAutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.calc.DropWeightRule
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.EffortEdit
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseRemoval
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.time.LocalDate
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn

/** Logging, editing or deleting sets and comments reschedules the automatic backup (DAT-02); reading does not. */
@RunWith(AndroidJUnit4::class)
class BackupSchedulingWorkoutRepositoryTest {
    private val day = LocalDate.parse("2026-12-02")
    private val stored = FakeWorkoutRepository()
    private val scheduler = FakeAutomaticBackupScheduler()
    private val workouts = BackupSchedulingWorkoutRepository(stored, scheduler)

    private fun set() = WorkoutSet(id = 0, exerciseId = 1, date = day, order = 0, weightKg = 100.0, reps = 5)

    @Test
    fun `every logged set pushes the backup back`() =
        runTest {
            workouts.addSet(set())
            assertEquals(1, scheduler.scheduled)
            workouts.addSet(set())
            assertEquals(2, scheduler.scheduled)
            assertEquals(2, stored.observeSetsOn(day).first().size)
        }

    @Test
    fun `editing and deleting sets and comments also push it back`() =
        runTest {
            val logged = workouts.addSet(set())
            workouts.updateSetValues(logged.copy(reps = 6))
            workouts.deleteSet(logged.id)
            workouts.updateSetComment(logged.id, "Felt easy")
            workouts.saveWorkoutComment(WorkoutComment(day, "Good session"))
            workouts.deleteWorkoutComment(day)
            assertEquals(6, scheduler.scheduled)
        }

    @Test
    fun `reordering, replacing and deleting a day's exercises and sets also push it back`() =
        runTest {
            val first = workouts.addSet(set())
            val second = workouts.addSet(set())
            workouts.addSet(set().copy(exerciseId = 2))
            workouts.reorderSets(day, exerciseId = 1, setIds = listOf(second.id, first.id))
            workouts.reorderExercises(day, listOf(2, 1))
            assertEquals(2, workouts.moveSetsToExercise(day, fromExerciseId = 1, toExerciseId = 3))
            workouts.deleteExercisesOn(day, listOf(3), WorkoutExerciseRemoval(1, 2, 0))
            assertEquals(3 + 4, scheduler.scheduled)
            assertEquals(listOf(2L), stored.observeSetsOn(day).first().map { it.exerciseId })
        }

    /**
     * Every function of [WorkoutRepository] is called on the wrapper. Those not named `get...` or `observe...` change
     * the log and must push the backup back; reads must not. A write added to the interface but not overridden in
     * the wrapper is passed through by delegation without scheduling, and fails here.
     */
    @Test
    fun `every write of the workout repository pushes the backup back and no read does`() {
        val wrong =
            WorkoutRepository::class.java.methods.sortedBy { it.toGenericString() }.mapNotNull { method ->
                val stored = FakeWorkoutRepository()
                val scheduler = FakeAutomaticBackupScheduler()
                val wrapper = BackupSchedulingWorkoutRepository(stored, scheduler)
                val logged = runBlocking { stored.addSet(set()) }
                call(wrapper, method, logged)
                val isRead = method.name.startsWith("get") || method.name.startsWith("observe")
                val expected = if (isRead) 0 else 1
                "${method.name}: scheduled ${scheduler.scheduled}, expected $expected"
                    .takeIf { scheduler.scheduled != expected }
            }
        assertEquals(emptyList<String>(), wrong)
    }

    /** Calls [method] on [target] with a sample value per parameter; a suspend function is run to completion. */
    private fun call(
        target: WorkoutRepository,
        method: Method,
        logged: WorkoutSet,
    ) {
        val isSuspend = method.parameterTypes.lastOrNull() == Continuation::class.java
        val types = if (isSuspend) method.parameterTypes.dropLast(1) else method.parameterTypes.toList()
        val arguments =
            types.map {
                // The only list of sets a write takes is the drops of addSetWithDrops (EFF-01); the others are ids.
                if (it == List::class.java && method.name == "addSetWithDrops") {
                    listOf(logged.copy(reps = 4))
                } else {
                    sample(it, logged) ?: fail("Add a sample ${it.simpleName} for ${method.name}")
                }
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
        type: Class<*>,
        logged: WorkoutSet,
    ): Any? =
        when (type) {
            java.lang.Long.TYPE, java.lang.Long::class.java -> {
                logged.id
            }

            java.lang.Integer.TYPE, java.lang.Integer::class.java -> {
                1
            }

            java.lang.Boolean.TYPE, java.lang.Boolean::class.java -> {
                true
            }

            String::class.java -> {
                "Felt easy"
            }

            LocalDate::class.java -> {
                day
            }

            WorkoutSet::class.java -> {
                logged.copy(reps = 6)
            }

            WorkoutComment::class.java -> {
                WorkoutComment(day, "Good session")
            }

            List::class.java -> {
                listOf(logged.id)
            }

            WorkoutExerciseRemoval::class.java -> {
                WorkoutExerciseRemoval(
                    exerciseCount = 1,
                    setCount = 1,
                    commentCount = 0,
                )
            }

            else -> {
                chainSample(type)
            }
        }

    /** Samples of the parameter types the writes of effort, drops and planned sets (EFF-01) add. */
    private fun chainSample(type: Class<*>): Any? =
        when (type) {
            SetValues::class.java -> SetValues(weightKg = 90.0, reps = 5)
            Effort::class.java -> Effort.of(8)
            EffortEdit::class.java -> EffortEdit.To(Effort.of(8))
            DropWeightRule::class.java -> DropWeightRule { parentKg, percent -> parentKg * percent / 100 }
            RecordRule::class.java -> RecordRule { _, _ -> emptySet() }
            else -> null
        }

    @Test
    fun `reading does not schedule anything`() =
        runTest {
            stored.addSet(set())
            workouts.observeSetsOn(day).first()
            workouts.getWorkoutDates()
            workouts.getSet(1)
            assertEquals(0, scheduler.scheduled)
        }

    @Test
    fun `a set is stored even when scheduling fails`() =
        runTest {
            scheduler.failure = IllegalStateException("WorkManager is not available")
            val logged = workouts.addSet(set())
            assertEquals(listOf(logged), stored.observeSetsOn(day).first())
        }
}
