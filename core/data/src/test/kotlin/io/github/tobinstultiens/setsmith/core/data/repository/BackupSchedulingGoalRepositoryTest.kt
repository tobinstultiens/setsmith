package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.domain.backup.FakeAutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeGoalRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.GoalRepository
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

/** Every change to an exercise goal (PRG-07) reschedules the automatic backup (DAT-02). */
@RunWith(AndroidJUnit4::class)
class BackupSchedulingGoalRepositoryTest {
    private val bench = Exercise(id = 1, name = "Bench", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val goal = Goal(id = 1, exerciseId = bench.id, type = GoalType.MAX_WEIGHT, target = 100.0)

    /** The bench press with one goal (id 1). */
    private fun fake() = FakeGoalRepository(FakeExerciseRepository(listOf(bench)), listOf(goal))

    @Test
    fun `each write that changed something pushes the backup back once`() =
        runTest {
            val scheduler = FakeAutomaticBackupScheduler()
            val goals = BackupSchedulingGoalRepository(fake(), scheduler)

            val added = goals.addGoal(goal.copy(id = 0, type = GoalType.WORKOUT_REPS, target = 30.0))!!
            goals.updateGoal(goal.copy(target = 110.0))
            goals.reorderGoals(listOf(added, 1))
            goals.deleteGoal(added)
            assertEquals(4, scheduler.scheduled)
        }

    @Test
    fun `a refused write changed nothing and schedules nothing`() =
        runTest {
            val scheduler = FakeAutomaticBackupScheduler()
            val fake = fake()
            val goals = BackupSchedulingGoalRepository(fake, scheduler)

            assertNull(goals.addGoal(goal.copy(id = 0, type = GoalType.MAX_WORKOUT_TIME)))
            assertNull(goals.addGoal(goal.copy(id = 0, exerciseId = 9)))
            assertFalse(goals.updateGoal(goal.copy(target = 0.0)))
            assertFalse(goals.updateGoal(goal.copy(id = 9)))
            assertFalse(goals.deleteGoal(9))
            assertEquals(0, scheduler.scheduled)
            assertEquals(listOf(goal), fake.all)
        }

    @Test
    fun `a change is stored even when scheduling fails`() =
        runTest {
            val scheduler = FakeAutomaticBackupScheduler().apply { failure = IllegalStateException("No WorkManager") }
            val fake = fake()

            assertEquals(true, BackupSchedulingGoalRepository(fake, scheduler).deleteGoal(1))
            assertEquals(emptyList<Goal>(), fake.all)
        }

    @Test
    fun `reading goals schedules nothing`() =
        runTest {
            val scheduler = FakeAutomaticBackupScheduler()
            val goals = BackupSchedulingGoalRepository(fake(), scheduler)

            assertEquals(listOf(goal), goals.observeGoals().first())
            assertEquals(0, goals.observeGoalSets().first().size)
            assertEquals(0, scheduler.scheduled)
        }

    /**
     * Every function of [GoalRepository] is called on the wrapper with a write that succeeds. Those not named
     * `get...` or `observe...` change the user's data and must push the backup back exactly once; reads must not. A
     * write added to the interface but not overridden in the wrapper is passed through by delegation without
     * scheduling, and fails here.
     */
    @Test
    fun `every write of the goal repository pushes the backup back once and no read does`() {
        val wrong =
            GoalRepository::class.java.methods.sortedBy { it.toGenericString() }.mapNotNull { method ->
                val scheduler = FakeAutomaticBackupScheduler()
                call(BackupSchedulingGoalRepository(fake(), scheduler), method)
                val isRead = method.name.startsWith("get") || method.name.startsWith("observe")
                val expected = if (isRead) 0 else 1
                "${method.name}: scheduled ${scheduler.scheduled}, expected $expected"
                    .takeIf { scheduler.scheduled != expected }
            }
        assertEquals(emptyList<String>(), wrong)
    }

    /** Calls [method] on [target] with a sample value per parameter; a suspend function is run to completion. */
    private fun call(
        target: GoalRepository,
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
            Goal::class.java -> if (methodName == "addGoal") goal.copy(id = 0) else goal.copy(target = 120.0)
            Long::class.javaPrimitiveType -> 1L
            List::class.java -> listOf(1L)
            else -> null
        }
}
