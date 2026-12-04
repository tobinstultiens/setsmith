package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.domain.backup.FakeAutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeRules
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseContents
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseNameTakenException
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdate
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdateResult
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WeightRewrite
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.time.LocalDate
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn

/**
 * Exercise management's writes (create, change with its history rewrites, delete with the sets, star, notes and
 * link from the training screen) reschedule the automatic backup (DAT-02); reading does not.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class BackupSchedulingExerciseRepositoryTest {
    private val day = LocalDate.parse("2026-12-02")
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val dispatcher = UnconfinedTestDispatcher()
    private var database: SetsmithDatabase? = null

    @After
    fun tearDown() {
        database?.close()
    }

    /** The real Room repository on a seeded database, with an exercise that has a set of 100 kg × 5. */
    private fun roomRepository(): Pair<RoomExerciseRepository, Exercise> {
        val opened = inMemoryDatabase(seeded = true).also { database = it }
        val repository = RoomExerciseRepository(opened.exerciseDao(), dispatcher)
        val workouts = RoomWorkoutRepository(opened.workoutSetDao(), opened.workoutCommentDao(), dispatcher)
        val starter =
            runBlocking {
                val id =
                    repository.addExercise(
                        bench.copy(
                            id = 0,
                            categoryId =
                                opened
                                    .categoryDao()
                                    .observeAll()
                                    .first()
                                    .first()
                                    .id,
                        ),
                    )
                repository.getExercise(id)!!
            }
        runBlocking { workouts.addSet(WorkoutSet(exerciseId = starter.id, date = day, weightKg = 100.0, reps = 5)) }
        return repository to starter
    }

    @Test
    fun `a type change, keeping the numbers and deleting an exercise each push the backup back once`() =
        runTest(dispatcher) {
            val (room, starter) = roomRepository()
            val scheduler = FakeAutomaticBackupScheduler()
            val exercises = BackupSchedulingExerciseRepository(room, scheduler)

            val pounds = starter.copy(weightUnit = ExerciseWeightUnit.POUNDS)
            val keep = WeightRewrite(UnitSystem.METRIC, UnitSystem.IMPERIAL)
            assertEquals(
                ExerciseUpdateResult.Updated,
                exercises.updateExercise(ExerciseUpdate(pounds, starter, keepNumbers = keep)),
            )
            assertEquals(1, scheduler.scheduled)

            val reps = pounds.copy(type = ExerciseType.REPS)
            val impact = TypeChangeRules.impact(pounds.type, reps.type, exercises.getLoggedSets(starter.id))
            assertEquals(ExerciseUpdateResult.Updated, exercises.updateExercise(ExerciseUpdate(reps, pounds, impact)))
            assertEquals(2, scheduler.scheduled)

            val deletion = exercises.deleteExercise(starter.id, exercises.getExerciseContents(starter.id)!!)
            assertEquals(ExerciseDeletion.Deleted(ExerciseContents(1)), deletion)
            assertEquals(3, scheduler.scheduled)
        }

    @Test
    fun `starring an exercise and changing its notes from the training screen each push the backup back once`() =
        runTest(dispatcher) {
            val (room, starter) = roomRepository()
            val scheduler = FakeAutomaticBackupScheduler()
            val exercises = BackupSchedulingExerciseRepository(room, scheduler)

            exercises.setFavourite(starter.id, true)
            assertEquals(1, scheduler.scheduled)
            assertEquals(true, exercises.getExercise(starter.id)!!.isFavourite)

            assertEquals(true, exercises.updateNotes(starter.id, "Arch", "https://example.com/bench"))
            assertEquals(2, scheduler.scheduled)

            // A refused link stores nothing and schedules nothing.
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { exercises.updateNotes(starter.id, "Changed", "javascript:alert(1)") }
            }
            assertEquals(2, scheduler.scheduled)
            assertEquals("Arch", exercises.getExercise(starter.id)!!.notes)
            // Reading the usage schedules nothing.
            exercises.observeExerciseUsage().first()
            assertEquals(2, scheduler.scheduled)
        }

    @Test
    fun `a taken name stores nothing and schedules nothing`() =
        runTest(dispatcher) {
            val scheduler = FakeAutomaticBackupScheduler()
            val exercises = BackupSchedulingExerciseRepository(FakeExerciseRepository(listOf(bench)), scheduler)

            assertThrows(ExerciseNameTakenException::class.java) {
                runBlocking { exercises.addExercise(bench.copy(id = 0, name = "bench press")) }
            }
            assertEquals(0, scheduler.scheduled)
        }

    @Test
    fun `a change is stored even when scheduling fails`() =
        runTest(dispatcher) {
            val stored = FakeExerciseRepository(listOf(bench))
            val scheduler = FakeAutomaticBackupScheduler().apply { failure = IllegalStateException("No WorkManager") }
            val exercises = BackupSchedulingExerciseRepository(stored, scheduler)

            val id = exercises.addExercise(bench.copy(id = 0, name = "Squat"))

            assertEquals("Squat", stored.getExercise(id)?.name)
        }

    /**
     * Every function of [ExerciseRepository] is called on the wrapper. Those not named `get...` or `observe...`
     * change data and must push the backup back once; reads must not. A write added to the interface but not
     * overridden in the wrapper is passed through by delegation without scheduling, and fails here.
     */
    @Test
    fun `every write of the exercise repository pushes the backup back and no read does`() {
        val wrong =
            ExerciseRepository::class.java.methods.sortedBy { it.toGenericString() }.mapNotNull { method ->
                val scheduler = FakeAutomaticBackupScheduler()
                val wrapper = BackupSchedulingExerciseRepository(FakeExerciseRepository(listOf(bench)), scheduler)
                call(wrapper, method)
                val isRead = method.name.startsWith("get") || method.name.startsWith("observe")
                val expected = if (isRead) 0 else 1
                "${method.name}: scheduled ${scheduler.scheduled}, expected $expected"
                    .takeIf { scheduler.scheduled != expected }
            }
        assertEquals(emptyList<String>(), wrong)
    }

    /** Calls [method] on [target] with a sample value per parameter; a suspend function is run to completion. */
    private fun call(
        target: ExerciseRepository,
        method: Method,
    ) {
        val isSuspend = method.parameterTypes.lastOrNull() == Continuation::class.java
        val types = if (isSuspend) method.parameterTypes.dropLast(1) else method.parameterTypes.toList()
        val arguments = types.map { sample(it) ?: fail("Add a sample ${it.simpleName} for ${method.name}") }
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
            java.lang.Long.TYPE, java.lang.Long::class.java -> bench.id
            Exercise::class.java -> bench.copy(id = 0, name = "Squat")
            ExerciseUpdate::class.java -> ExerciseUpdate(bench.copy(name = "Flat Bench Press"), bench)
            ExerciseContents::class.java -> ExerciseContents(0)
            java.lang.Boolean.TYPE -> true
            java.lang.Double::class.java -> 15.0
            String::class.java -> ""
            else -> null
        }
}
