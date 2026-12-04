package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.Room
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomGoalRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomHistoryDeletionRepository
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeImpact
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeRules
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseContents
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdate
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdateResult
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Exercise goals (PRG-07) on the real repositories: on the bundled SQLite driver the app ships
 * ([BundledDriverGoalStorageTest]) and on the framework driver of the in-memory test database
 * ([InMemoryGoalStorageTest]). Goals are stored only when valid for their exercise's type, keep their order, are
 * reordered in one transaction, go with their exercise, survive history deletion, and a type change deletes exactly
 * those that no longer apply, in its own transaction.
 */
abstract class GoalStorageTest {
    internal lateinit var database: SetsmithDatabase
    private lateinit var goals: RoomGoalRepository
    private lateinit var exercises: RoomExerciseRepository
    private lateinit var bench: Exercise
    private lateinit var squat: Exercise
    private val start = LocalDate.of(2026, 3, 1)

    internal abstract fun openDatabase(): SetsmithDatabase

    internal abstract fun deleteDatabase()

    @Before
    fun setUp() {
        deleteDatabase()
        database = openDatabase()
        goals = RoomGoalRepository(database.goalDao, Dispatchers.IO)
        exercises = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
        runBlocking {
            val lifts = exercises.observeExercises().first().filter { it.type == ExerciseType.WEIGHT_AND_REPS }
            bench = lifts[0]
            squat = lifts[1]
            database.workoutSetDao().insertAtEnd(set(bench.id, date = start, weightKg = 100.0, reps = 5))
            database.workoutSetDao().insertAtEnd(set(bench.id, date = start.plusDays(7), weightKg = 105.0, reps = 3))
            database.workoutSetDao().insertAtEnd(set(squat.id, date = start, weightKg = 140.0, reps = 5))
        }
    }

    @After
    fun tearDown() {
        database.close()
        deleteDatabase()
    }

    private fun goal(
        exercise: Exercise,
        type: GoalType,
        target: Double = 100.0,
    ) = Goal(exerciseId = exercise.id, type = type, target = target)

    @Test
    fun goalsAreStoredInTheOrderTheyWereAddedWithTheirDatesAndChangedInPlace() =
        runBlocking {
            val first = goals.addGoal(goal(bench, GoalType.MAX_WEIGHT).copy(start = start, end = start))!!
            val second = goals.addGoal(goal(squat, GoalType.WORKOUT_REPS, 50.0))!!
            assertEquals(
                listOf(
                    Goal(first, bench.id, GoalType.MAX_WEIGHT, 100.0, start, start, position = 0),
                    Goal(second, squat.id, GoalType.WORKOUT_REPS, 50.0, position = 1),
                ),
                goals.observeGoals().first(),
            )
            val changed = Goal(first, squat.id, GoalType.ESTIMATED_ONE_REP_MAX, 160.0, end = start, position = 7)
            assertTrue(goals.updateGoal(changed))
            // Everything but the position is written.
            assertEquals(changed.copy(position = 0), goals.observeGoals().first().first())
            assertTrue(goals.deleteGoal(second))
            assertFalse(goals.deleteGoal(second))
            assertEquals(listOf(first), goals.observeGoals().first().map { it.id })
        }

    @Test
    fun anInvalidGoalOrOneForAMissingExerciseIsNotStored() =
        runBlocking {
            val stored = goals.addGoal(goal(bench, GoalType.MAX_WEIGHT))!!
            assertNull(goals.addGoal(goal(bench, GoalType.MAX_WEIGHT, target = 0.0)))
            assertNull(goals.addGoal(goal(bench, GoalType.MAX_WEIGHT).copy(start = start, end = start.minusDays(1))))
            assertNull(goals.addGoal(goal(bench, GoalType.MAX_WORKOUT_DISTANCE)))
            assertNull(goals.addGoal(goal(bench, GoalType.MAX_WEIGHT).copy(exerciseId = 9_999)))
            assertFalse(goals.updateGoal(goal(bench, GoalType.MAX_WORKOUT_TIME).copy(id = stored)))
            assertFalse(goals.updateGoal(goal(bench, GoalType.MAX_WEIGHT).copy(id = 9_999)))
            assertEquals(listOf(goal(bench, GoalType.MAX_WEIGHT).copy(id = stored)), goals.observeGoals().first())
        }

    @Test
    fun theSetsOfExercisesWithGoalsComeInDateAndSetOrder() =
        runBlocking {
            assertEquals(emptyList<Long>(), goals.observeGoalSets().first().map { it.id })
            goals.addGoal(goal(bench, GoalType.MAX_WEIGHT))
            val sets = goals.observeGoalSets().first()
            assertEquals(listOf(bench.id, bench.id), sets.map { it.exerciseId })
            assertEquals(listOf(100.0, 105.0), sets.map { it.weightKg })
        }

    @Test
    fun aReorderIsOneTransactionAndReconcilesWithWhatIsStored() =
        runBlocking {
            val ids = (1..4).map { goals.addGoal(goal(bench, GoalType.MAX_WEIGHT, 100.0 + it))!! }
            goals.reorderGoals(listOf(ids[3], ids[1], ids[0], ids[2]))
            assertEquals(listOf(ids[3], ids[1], ids[0], ids[2]), goals.observeGoals().first().map { it.id })
            assertEquals(listOf(0, 1, 2, 3), goals.observeGoals().first().map { it.position })
            // A stale order: a goal deleted meanwhile is dropped, one added meanwhile follows at the end.
            goals.deleteGoal(ids[1])
            val added = goals.addGoal(goal(squat, GoalType.WORKOUT_REPS, 20.0))!!
            goals.reorderGoals(listOf(ids[2], ids[1], ids[0], ids[3]))
            assertEquals(listOf(ids[2], ids[0], ids[3], added), goals.observeGoals().first().map { it.id })
            // Reorders racing each other each leave a complete order: every goal once, positions 0 to 3.
            listOf(listOf(added, ids[0]), listOf(ids[3], ids[2]), listOf(ids[0], ids[3]))
                .map { order -> async(Dispatchers.IO) { goals.reorderGoals(order) } }
                .awaitAll()
            val after = goals.observeGoals().first()
            assertEquals(setOf(ids[0], ids[2], ids[3], added), after.map { it.id }.toSet())
            assertEquals(listOf(0, 1, 2, 3), after.map { it.position })
        }

    @Test
    fun deletingAnExerciseDeletesItsGoalsAndOnlyThose() =
        runBlocking {
            goals.addGoal(goal(bench, GoalType.MAX_WEIGHT))
            goals.addGoal(goal(bench, GoalType.WORKOUT_VOLUME, 1000.0))
            val kept = goals.addGoal(goal(squat, GoalType.MAX_WEIGHT, 150.0))!!
            val contents = exercises.getExerciseContents(bench.id)!!
            assertEquals(ExerciseContents(setCount = 2, goalCount = 2), contents)
            assertEquals(ExerciseContents(setCount = 1, goalCount = 1), exercises.getExerciseContents(squat.id))
            assertTrue(exercises.deleteExercise(bench.id, contents) is ExerciseDeletion.Deleted)
            assertEquals(listOf(kept), goals.observeGoals().first().map { it.id })
            assertEquals(emptyList<String>(), database.pragmaRows("PRAGMA foreign_key_check"))
        }

    @Test
    fun aDeleteConfirmedWithOutdatedGoalCountsDeletesNothing() =
        runBlocking {
            val shown = exercises.getExerciseContents(bench.id)!!
            assertEquals(0, shown.goalCount)
            val added = goals.addGoal(goal(bench, GoalType.MAX_WEIGHT))!!

            val refused = exercises.deleteExercise(bench.id, shown)
            assertEquals(ExerciseDeletion.Changed(shown.copy(goalCount = 1)), refused)
            assertEquals(listOf(added), goals.observeGoals().first().map { it.id })
            assertEquals(bench.id, exercises.getExercise(bench.id)?.id)
        }

    @Test
    fun deletingWorkoutHistoryLeavesTheGoals() =
        runBlocking {
            goals.addGoal(goal(bench, GoalType.MAX_WEIGHT))
            goals.addGoal(goal(squat, GoalType.MAX_WEIGHT, 150.0))
            val before = goals.observeGoals().first()
            val history = RoomHistoryDeletionRepository(database.workoutSetDao(), Dispatchers.IO)
            val counts = history.observeCounts(HistoryScope.All).first()
            val result = history.deleteIfCountsAre(HistoryScope.All, counts, RecordRule { _, _ -> emptySet() })
            assertTrue(result is HistoryDeletion.Deleted)
            assertEquals(before, goals.observeGoals().first())
            assertEquals(emptyList<Long>(), goals.observeGoalSets().first().map { it.id })
        }

    @Test
    fun aTypeChangeDeletesTheGoalsThatNoLongerApplyInItsTransaction() =
        runBlocking {
            val weight = goals.addGoal(goal(bench, GoalType.MAX_WEIGHT))!!
            val reps = goals.addGoal(goal(bench, GoalType.WORKOUT_REPS, 20.0))!!
            val other = goals.addGoal(goal(squat, GoalType.MAX_WEIGHT, 150.0))!!
            val history = exercises.getLoggedSets(bench.id)
            val goalTypes = listOf(GoalType.MAX_WEIGHT, GoalType.WORKOUT_REPS)
            val impact = TypeChangeRules.impact(bench.type, ExerciseType.REPS, history, goalTypes)
            assertEquals(1, impact.deletedGoals)

            // A confirmation that counted no goals is refused, and nothing changes.
            val stale = impact.copy(deletedGoals = 0)
            val refused = exercises.updateExercise(ExerciseUpdate(bench.copy(type = ExerciseType.REPS), bench, stale))
            assertEquals(ExerciseUpdateResult.Changed, refused)
            assertEquals(listOf(weight, reps, other), goals.observeGoals().first().map { it.id })

            val result = exercises.updateExercise(ExerciseUpdate(bench.copy(type = ExerciseType.REPS), bench, impact))
            assertEquals(ExerciseUpdateResult.Updated, result)
            assertEquals(listOf(reps, other), goals.observeGoals().first().map { it.id })
            assertEquals(ExerciseType.REPS, exercises.getExercise(bench.id)?.type)
        }

    @Test
    fun aChangeBetweenTypesWithAWeightKeepsTheMaxWeightGoal() =
        runBlocking {
            val weight = goals.addGoal(goal(bench, GoalType.MAX_WEIGHT))!!
            val volume = goals.addGoal(goal(bench, GoalType.WORKOUT_VOLUME, 2000.0))!!
            val history = exercises.getLoggedSets(bench.id)
            val goalTypes = listOf(GoalType.MAX_WEIGHT, GoalType.WORKOUT_VOLUME)
            val toWeight = TypeChangeRules.impact(bench.type, ExerciseType.WEIGHT, history, goalTypes)
            assertEquals(1, toWeight.deletedGoals)

            val update = ExerciseUpdate(bench.copy(type = ExerciseType.WEIGHT), bench, toWeight)
            assertEquals(ExerciseUpdateResult.Updated, exercises.updateExercise(update))
            assertEquals(listOf(weight), goals.observeGoals().first().map { it.id })
            assertFalse(volume in database.goalDao.getAll().map { it.id })

            // Weight only to weight and distance: the max weight goal still applies, nothing is asked about goals.
            val weightOnly = exercises.getExercise(bench.id)!!
            val toDistance =
                TypeChangeRules.impact(
                    weightOnly.type,
                    ExerciseType.WEIGHT_AND_DISTANCE,
                    exercises.getLoggedSets(bench.id),
                    listOf(GoalType.MAX_WEIGHT),
                )
            assertEquals(0, toDistance.deletedGoals)
            val second =
                ExerciseUpdate(weightOnly.copy(type = ExerciseType.WEIGHT_AND_DISTANCE), weightOnly, toDistance)
            assertEquals(ExerciseUpdateResult.Updated, exercises.updateExercise(second))
            assertEquals(listOf(weight), goals.observeGoals().first().map { it.id })
            // A new max weight goal on the weight-and-distance exercise is stored too.
            assertTrue(goals.addGoal(goal(bench, GoalType.MAX_WEIGHT, 150.0)) != null)
        }

    @Test
    fun aTypeChangeThatDeletesOnlyGoalsStillAsksAndAGoalOfAnUnknownTypeIsLeftAlone() =
        runBlocking {
            val reps = goals.addGoal(goal(squat, GoalType.WORKOUT_REPS, 20.0))!!
            database.useWriterConnection { transactor ->
                transactor.usePrepared(
                    "INSERT INTO goal (exercise_id, goal_type, target, position) VALUES (${squat.id}, 'LATER', 1, 5)",
                ) { it.step() }
            }
            // Only the reps goal is listed; the unknown one is neither listed, counted nor deleted.
            assertEquals(listOf(reps), goals.observeGoals().first().map { it.id })
            database.workoutSetDao().deleteById(
                goals
                    .observeGoalSets()
                    .first()
                    .single()
                    .id,
            )
            val impact =
                TypeChangeRules.impact(
                    squat.type,
                    ExerciseType.TIME,
                    emptyList(),
                    listOf(GoalType.WORKOUT_REPS),
                )
            assertEquals(TypeChangeImpact(squat.type, ExerciseType.TIME, 0, 0, 0, deletedGoals = 1), impact)
            assertTrue(impact.needsConfirmation)
            val update = ExerciseUpdate(squat.copy(type = ExerciseType.TIME), squat, impact)
            assertEquals(ExerciseUpdateResult.Updated, exercises.updateExercise(update))
            assertEquals(emptyList<Goal>(), goals.observeGoals().first())
            assertEquals(1, database.goalDao.getAll().size)
        }
}

/** [GoalStorageTest] on a database file opened with the bundled SQLite driver, as the app opens it. */
@RunWith(AndroidJUnit4::class)
class BundledDriverGoalStorageTest : GoalStorageTest() {
    override fun openDatabase(): SetsmithDatabase =
        Room
            .databaseBuilder(context, SetsmithDatabase::class.java, FILE)
            .applySetsmithConfiguration(BundledSQLiteDriver())
            .build()

    override fun deleteDatabase() {
        context.deleteDatabase(FILE)
    }

    private companion object {
        const val FILE = "goals.db"
    }
}

/** [GoalStorageTest] on the in-memory test database (framework driver), seeded like the app's. */
@RunWith(AndroidJUnit4::class)
class InMemoryGoalStorageTest : GoalStorageTest() {
    override fun openDatabase(): SetsmithDatabase = inMemoryDatabase(seeded = true)

    override fun deleteDatabase() = Unit
}
